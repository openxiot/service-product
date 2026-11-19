package cc.openxiot.product.db.product.firmware;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * 固件版本，对应 xiot-core 的 GenericVersion。
 * name 是版本名称（显示用），code 是版本代码（比较 / 唯一 key 用）。
 * 存成 ProductFirmwareInstanceEntity.version 这个内嵌对象。
 */
@RegisterForReflection
public class ProductFirmwareVersion {

    public String name;

    public int code;

    public ProductFirmwareVersion() {
    }

    public ProductFirmwareVersion(String name, int code) {
        this.name = name;
        this.code = code;
    }
}