package cc.openxiot.product.api.product.manual;

import cc.openxiot.common.person.PersonConvertor;
import cc.openxiot.product.db.product.ProductEntity;
import cc.openxiot.product.db.product.ProductRepository;
import cc.openxiot.product.db.product.manual.ProductManualEntity;
import cc.openxiot.product.db.product.manual.ProductManualMapper;
import cn.geekcity.xiot.spec.by.Creator;
import cn.geekcity.xiot.spec.by.Updater;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import cn.geekcity.xiot.spec.product.manual.ProductManual;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.bson.types.ObjectId;

@ApplicationScoped
public class ProductManualService {

    @Inject
    ProductRepository repository;

    public ProductManual findById(String productId) {
        ProductEntity product = findProduct(productId);

        if (product.manual == null) {
            // 首次进入且未保存过，返回空配置而不是 404，保证前端可直接编辑
            return ProductManualMapper.empty();
        }

        return ProductManualMapper.toManual(product.manual);
    }

    /** 新增或覆盖（upsert）：新记录设置 creator，已有记录检查生命周期可编辑后仅更新页面。 */
    public void update(String productId, ProductManual manual, Creator creator, Updater updater) {
        ProductEntity product = findProduct(productId);

        if (product.manual == null) {
            ProductManualEntity entity = ProductManualMapper.toEntity(manual);
            // 首次创建固定 development，防止客户端借 PUT 直接把状态定成 released/preview
            entity.lifecycle = Lifecycle.DEVELOPMENT.toString();
            entity.creator = PersonConvertor.of(creator);
            entity.updater = PersonConvertor.of(updater);
            product.manual = entity;
        } else {
            checkEditable(product.manual);

            ProductManualEntity fresh = ProductManualMapper.toEntity(manual);
            product.manual.pages = fresh.pages;
            product.manual.updater = PersonConvertor.of(updater);
        }

        repository.update(product);
    }

    public void updateLifecycle(String productId, Lifecycle lifecycle, Updater updater) {
        ProductEntity product = findProduct(productId);

        if (product.manual == null) {
            throw new IllegalArgumentException("product manual not found");
        }

        product.manual.lifecycle = lifecycle.toString();
        product.manual.updater = PersonConvertor.of(updater);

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

    private static void checkEditable(ProductManualEntity manual) {
        Lifecycle lifecycle = Lifecycle.of(manual.lifecycle);

        if (lifecycle == Lifecycle.RELEASED) {
            throw new IllegalArgumentException("product manual is released");
        }

        if (lifecycle == Lifecycle.PREVIEW) {
            throw new IllegalArgumentException("product manual is preview");
        }
    }
}