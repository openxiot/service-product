package cc.openxiot.product.db.product.firmware;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * 简单固件实例上传后的产物信息。
 */
@RegisterForReflection
public class ProductFirmwareSimpleEntity {

    public String memo;

    public String releaseNote;

    public String url;

    public Long size;

    public String md5;

    public String sha256;
}