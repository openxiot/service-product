package cc.openxiot.product.db.product.wizard;

import cc.openxiot.common.person.Person;
import io.quarkus.runtime.annotations.RegisterForReflection;

import java.util.List;

/**
 * 产品配网引导，内嵌在 ProductEntity.wizard 中。
 * 每个产品只有一条，保存最新的步骤配置。
 */
@RegisterForReflection
public class ProductWizardEntity {

    public List<ProductWizardStepEntity> steps;

    public String lifecycle;

    public Person creator;

    public Person updater;
}