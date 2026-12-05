package com.hpwtop.core.notify.record;

import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** 短信和邮件统一发送记录。独立事务确保业务回滚后仍保留发送结果，不保存验证码或正文。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotifySendRecordService {
    private final JdbcTemplate jdbc;

    private <T> T independent(Supplier<T> action) {
        var tx = new TransactionTemplate(new DataSourceTransactionManager(Objects.requireNonNull(jdbc.getDataSource())));
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return tx.execute(status -> action.get());
    }

    public long begin(String channel, String scene, String recipient, String subject, String provider, Integer expireMinutes) {
        Long user = null;
        var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof com.hpwtop.core.security.jwt.JwtUser principal) user=principal.getUserId();
        final Long senderId=user;
        String userType = user == null ? null : HpwtopSecurityUtil.getCurrentUserType().name();
        return independent(() -> jdbc.queryForObject(
            "INSERT INTO base_sys_send_record(channel,scene,recipient,subject,provider,status,user_id,user_type,expire_at)"
                + " VALUES(?,?,?,?,?,'sending',?,?,?) RETURNING id",
            Long.class, channel, trim(scene,64), trim(recipient,254), trim(subject,255), provider, senderId, userType,
            expireMinutes == null ? null : Timestamp.from(Instant.now().plusSeconds(expireMinutes * 60L))));
    }

    /** 发送已发生后，记录更新异常不能使调用方重复发送。 */
    public void finish(long id, boolean success, String requestId, String errorCode, String errorMessage) {
        try {
            independent(() -> jdbc.update("UPDATE base_sys_send_record SET status=?,request_id=?,error_code=?,error_message=?,"
                + "completed_at=now(),duration_ms=greatest(0,(extract(epoch FROM (now()-created_at))*1000)::bigint) WHERE id=?",
                success ? "success" : "failed",trim(requestId,128),trim(errorCode,64),trim(errorMessage,500),id));
        } catch (Exception ex) {
            log.error("发送记录结果更新失败 recordId={} success={}",id,success,ex);
        }
    }

    public Map<String,Object> page(Map<String,Object> form) {
        int page=number(form.get("page"),1),size=number(form.get("size"),20);
        if(page<1 || size<1 || size>100)throw new HpwtopException("分页参数无效",400);
        StringBuilder where=new StringBuilder(" WHERE true"); List<Object> args=new ArrayList<>();
        filter(where,args,form,"channel",Set.of("sms","email"));
        filter(where,args,form,"status",Set.of("sending","success","failed"));
        String keyword=Objects.toString(form.get("keyWord"),"").trim();
        if(keyword.length()>254)throw new HpwtopException("搜索内容过长",400);
        if(!keyword.isBlank()) {
            where.append(" AND (position(lower(?) in lower(recipient))>0 OR position(lower(?) in lower(scene))>0 OR position(lower(?) in lower(subject))>0 OR position(lower(?) in lower(request_id))>0)");
            args.addAll(Collections.nCopies(4,keyword));
        }
        long count=jdbc.queryForObject("SELECT count(*) FROM base_sys_send_record"+where,Long.class,args.toArray());
        args.add(size);args.add((long)(page-1)*size);
        var rows=jdbc.queryForList("SELECT id,channel,scene,recipient,subject,provider,status,request_id,error_code,error_message,user_id,user_type,created_at,completed_at,expire_at,duration_ms FROM base_sys_send_record"
            +where+" ORDER BY id DESC LIMIT ? OFFSET ?",args.toArray());
        return Map.of("list",rows,"pagination",Map.of("page",page,"size",size,"total",count));
    }
    private void filter(StringBuilder where,List<Object> args,Map<String,Object> form,String field,Set<String> allowed) {
        String value=Objects.toString(form.get(field),"");
        if(value.isBlank())return;
        if(!allowed.contains(value))throw new HpwtopException("筛选条件无效",400);
        where.append(" AND ").append(field).append("=?");args.add(value);
    }
    private int number(Object value,int fallback){try{return value==null?fallback:Integer.parseInt(value.toString());}catch(NumberFormatException e){throw new HpwtopException("分页参数无效",400);}}
    private String trim(String value,int limit){return value==null?null:value.substring(0,Math.min(limit,value.length()));}
}
