package cc.openxiot.product.api.product.firmware;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * service-storage {@code GET /storage/upload/url} 的响应信封（OxResponse 形状）。
 */
@RegisterForReflection
public class StorageUploadResponse {

    public boolean success;
    public String message;
    public Data data;

    @RegisterForReflection
    public static class Data {
        public String upload;
        public String download;
        public String originalFilename;
    }
}
