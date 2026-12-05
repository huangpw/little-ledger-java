package com.hpwtop.core.base;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.hutool.json.JSONObject;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.R;
import com.hpwtop.modules.space.entity.SpaceTypeEntity;
import com.hpwtop.modules.space.service.SpaceTypeService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

class BaseControllerUpdateTest {
    private SpaceTypeService service;
    private TestController controller;

    @BeforeEach
    void setUp() {
        service = mock(SpaceTypeService.class);
        controller = new TestController(service);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0, -1})
    void rejectsInvalidIdBeforeQuery(Long id) {
        SpaceTypeEntity category = new SpaceTypeEntity();
        category.setId(id);
        category.setParentId(11);
        HpwtopException error = assertThrows(HpwtopException.class,
            () -> controller.submit(category, new JSONObject()));
        assertEquals(400, error.getCode());
        verifyNoInteractions(service);
    }

    @Test
    void rejectsNullBodyBeforeQuery() {
        assertEquals(400, assertThrows(HpwtopException.class,
            () -> controller.submit(null, new JSONObject())).getCode());
        verifyNoInteractions(service);
    }

    @Test
    void rejectsMissingRecordWithoutUpdate() {
        SpaceTypeEntity category = new SpaceTypeEntity();
        category.setId(12L);
        when(service.getById(12L)).thenReturn(null);
        assertEquals(404, assertThrows(HpwtopException.class,
            () -> controller.submit(category, new JSONObject())).getCode());
        verify(service, never()).update(any(JSONObject.class), any(SpaceTypeEntity.class));
    }

    @Test
    void updatesExistingChildAndPreservesOmittedFields() {
        SpaceTypeEntity existing = new SpaceTypeEntity();
        existing.setId(12L);
        existing.setParentId(11);
        existing.setCode("digital");
        existing.setName("原名称");
        when(service.getById(12L)).thenReturn(existing);
        SpaceTypeEntity request = new SpaceTypeEntity();
        request.setId(12L);
        JSONObject params = new JSONObject().set("id", 12L).set("name", "数码");

        assertEquals(1000, controller.submit(request, params).getCode());

        ArgumentCaptor<SpaceTypeEntity> updated = ArgumentCaptor.forClass(SpaceTypeEntity.class);
        verify(service).update(eq(params), updated.capture());
        assertEquals(12L, updated.getValue().getId());
        assertEquals(11, updated.getValue().getParentId());
        assertEquals("digital", updated.getValue().getCode());
        assertEquals("数码", updated.getValue().getName());
    }

    private static class TestController extends BaseController<SpaceTypeService, SpaceTypeEntity> {
        TestController(SpaceTypeService service) {
            this.service = service;
            this.entityClass = SpaceTypeEntity.class;
        }

        R submit(SpaceTypeEntity entity, JSONObject params) {
            return update(entity, params);
        }

        @Override
        protected void init(HttpServletRequest request, JSONObject params) {
        }
    }
}
