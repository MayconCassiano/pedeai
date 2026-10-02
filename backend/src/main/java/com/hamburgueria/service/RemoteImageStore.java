package com.hamburgueria.service;

public interface RemoteImageStore {

    boolean enabled();

    void upload(String objectPath, byte[] content, String contentType);

    String publicUrl(String objectPath);
}
