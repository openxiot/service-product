package cc.openxiot.product.db.product.manual;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * 说明书的单个页面。
 */
@RegisterForReflection
public class ProductManualPageEntity {

    public int index;

    public String url;
}