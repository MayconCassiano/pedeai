package com.hamburgueria.service;

import java.util.Optional;

public interface RemoteImageStore {

    boolean enabled();

    void upload(String objectPath, byte[] content, String contentType);

    default void delete(String objectPath) {
    }

    String publicUrl(String objectPath);

    default Optional<RemoteObject> download(String objectPath) {
        return Optional.empty();
    }

    default boolean urlConfigured() {
        return false;
    }

    default boolean keyConfigured() {
        return false;
    }

    default String bucketName() {
        return "";
    }

    record RemoteObject(byte[] bytes, String contentType) {}
}
