package cc.openxiot.product.db.product.wizard;

import cc.openxiot.common.person.PersonConvertor;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import cn.geekcity.xiot.spec.product.wizard.ProductWizard;

import java.util.ArrayList;
import java.util.List;

public class ProductWizardMapper {

    public static ProductWizardEntity toEntity(ProductWizard wizard) {
        if (wizard == null) {
            return null;
        }

        ProductWizardEntity entity = new ProductWizardEntity();
        entity.steps = toStepEntities(wizard.steps());
        entity.lifecycle = normalize(wizard.lifecycle());
        entity.creator = PersonConvertor.of(wizard.creator());
        entity.updater = PersonConvertor.of(wizard.updater());
        return entity;
    }

    public static ProductWizard toWizard(ProductWizardEntity entity) {
        if (entity == null) {
            return null;
        }

        ProductWizard wizard = new ProductWizard()
                .steps(toSteps(entity.steps))
                .lifecycle(normalize(entity.lifecycle));

        if (entity.creator != null && entity.creator.timestamp != null) {
            wizard.creator(PersonConvertor.toCreator(entity.creator));
        }

        wizard.updater(PersonConvertor.toUpdater(entity.updater));

        return wizard;
    }

    // 空配网引导默认 development，避免 Client 拿到 undefined
    public static ProductWizard empty() {
        return new ProductWizard()
                .steps(new ArrayList<>())
                .lifecycle(Lifecycle.DEVELOPMENT);
    }

    private static List<ProductWizardStepEntity> toStepEntities(List<ProductWizard.Step> steps) {
        List<ProductWizardStepEntity> list = new ArrayList<>();

        if (steps != null) {
            for (ProductWizard.Step step : steps) {
                ProductWizardStepEntity entity = new ProductWizardStepEntity();
                entity.index = step.index();
                entity.image = step.image();
                entity.description = step.description();
                list.add(entity);
            }
        }

        return list;
    }

    private static List<ProductWizard.Step> toSteps(List<ProductWizardStepEntity> steps) {
        List<ProductWizard.Step> list = new ArrayList<>();

        if (steps != null) {
            for (ProductWizardStepEntity step : steps) {
                list.add(new ProductWizard.Step()
                        .index(step.index)
                        .image(step.image)
                        .description(step.description));
            }
        }

        return list;
    }

    private static String normalize(Lifecycle lifecycle) {
        Lifecycle value = lifecycle == null || lifecycle == Lifecycle.UNDEFINED ? Lifecycle.DEVELOPMENT : lifecycle;
        return value.toString();
    }

    private static String normalize(String lifecycle) {
        return normalize(Lifecycle.of(lifecycle));
    }
}