package cc.openxiot.product.db.product.manual;

import cc.openxiot.common.person.Person;
import io.quarkus.runtime.annotations.RegisterForReflection;

import java.util.List;

/**
 * 产品说明书，内嵌在 ProductEntity.manual 中。
 * 每个产品只有一条，保存最新的页面配置。
 */
@RegisterForReflection
public class ProductManualEntity {

    public List<ProductManualPageEntity> pages;

    public String lifecycle;

    public Person creator;

    public Person updater;
}