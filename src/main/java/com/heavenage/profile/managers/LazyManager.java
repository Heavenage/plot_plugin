package com.heavenage.profile.managers;

public class LazyManager<T>{
    private T instance;

    public T get() {
        return instance;
    }

    public void init(T instance){
        this.instance = instance;
    }
}
