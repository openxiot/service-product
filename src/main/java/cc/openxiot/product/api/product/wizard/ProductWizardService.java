package cc.openxiot.product.api.product.wizard;

import cc.openxiot.common.person.PersonConvertor;
import cc.openxiot.product.db.product.ProductEntity;
import cc.openxiot.product.db.product.ProductRepository;
import cc.openxiot.product.db.product.wizard.ProductWizardEntity;
import cc.openxiot.product.db.product.wizard.ProductWizardMapper;
import cn.geekcity.xiot.spec.by.Creator;
import cn.geekcity.xiot.spec.by.Updater;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import cn.geekcity.xiot.spec.product.wizard.ProductWizard;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.bson.types.ObjectId;

@ApplicationScoped
public class ProductWizardService {

    @Inject
    ProductRepository repository;

    public ProductWizard findById(String productId) {
        ProductEntity product = findProduct(productId);

        if (product.wizard == null) {
            // 首次进入且未保存过，返回空配置而不是 404，保证前端可直接编辑
            return ProductWizardMapper.empty();
        }

        return ProductWizardMapper.toWizard(product.wizard);
    }

    /** 新增或覆盖（upsert）：新记录设置 creator，已有记录检查生命周期可编辑后仅更新步骤。 */
    public void update(String productId, ProductWizard wizard, Creator creator, Updater updater) {
        ProductEntity product = findProduct(productId);

        if (product.wizard == null) {
            ProductWizardEntity entity = ProductWizardMapper.toEntity(wizard);
            // 首次创建固定 development，防止客户端借 PUT 直接把状态定成 released/preview
            entity.lifecycle = Lifecycle.DEVELOPMENT.toString();
            entity.creator = PersonConvertor.of(creator);
            entity.updater = PersonConvertor.of(updater);
            product.wizard = entity;
        } else {
            checkEditable(product.wizard);

            ProductWizardEntity fresh = ProductWizardMapper.toEntity(wizard);
            product.wizard.steps = fresh.steps;
            product.wizard.updater = PersonConvertor.of(updater);
        }

        repository.update(product);
    }

    public void updateLifecycle(String productId, Lifecycle lifecycle, Updater updater) {
        ProductEntity product = findProduct(productId);

        if (product.wizard == null) {
            throw new IllegalArgumentException("product wizard not found");
        }

        product.wizard.lifecycle = lifecycle.toString();
        product.wizard.updater = PersonConvertor.of(updater);

        repository.update(product);
    }

    public ProductEntity findProduct(String productId) {
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException("productId is empty");
        }

        ProductEntity product = repository.findById(new ObjectId(productId));
        if (product == null) {
            throw new IllegalArgumentException("product not found");
        }

        return product;
    }

    private static void checkEditable(ProductWizardEntity wizard) {
        Lifecycle lifecycle = Lifecycle.of(wizard.lifecycle);

        if (lifecycle == Lifecycle.RELEASED) {
            throw new IllegalArgumentException("product wizard is released");
        }

        if (lifecycle == Lifecycle.PREVIEW) {
            throw new IllegalArgumentException("product wizard is preview");
        }
    }
}