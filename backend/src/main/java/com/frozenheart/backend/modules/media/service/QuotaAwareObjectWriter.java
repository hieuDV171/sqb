package com.frozenheart.backend.modules.media.service;

import io.minio.PutObjectArgs;

public interface QuotaAwareObjectWriter {
    void putObject(PutObjectArgs args) throws Exception;
}
