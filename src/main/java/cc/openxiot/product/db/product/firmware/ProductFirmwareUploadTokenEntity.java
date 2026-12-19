package cc.openxiot.product.db.product.firmware;

import cc.openxiot.common.person.Person;
import io.quarkus.runtime.annotations.RegisterForReflection;

import java.util.Date;

/**
 * 固件上传 Token，内嵌在 ProductEntity.firmwareUploadTokens 中。
 * 绑定到一个固件组（firmwareName），上传时产品与固件组均由 Token 推出。
 * 改/删以 id（ObjectId hex）寻址，不用 token 值寻址，避免密钥进 URL/日志。
 */
@RegisterForReflection
public class ProductFirmwareUploadTokenEntity {

    public String id;

    public String name;

    // 绑定的固件组名（创建后不可改）
    public String firmwareName;

    // "fwup_" + Base64URL(32 字节随机数)，明文存储
    public String token;

    public Person creator;

    public Date createTime;

    // null = 永不过期（默认）
    public Date expireTime;

    // 最近一次成功上传时间；null = 从未使用
    public Date lastUsedTime;

    /** 已过期判断：expireTime 为 null 视为永不过期。 */
    public boolean isExpired(Date now) {
        return expireTime != null && !expireTime.after(now);
    }
}
