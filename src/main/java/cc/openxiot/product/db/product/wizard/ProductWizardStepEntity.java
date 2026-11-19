package cc.openxiot.product.db.product.wizard;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * 配网引导的单个步骤。
 */
@RegisterForReflection
public class ProductWizardStepEntity {

    public int index;

    public String image;

    public String description;
}