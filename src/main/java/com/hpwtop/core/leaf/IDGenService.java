package com.hpwtop.core.leaf;

public interface IDGenService {
    long next(String key);
    void init();
}
