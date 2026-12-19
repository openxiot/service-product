package cc.openxiot.product.api.product.firmware;

import cc.openxiot.common.person.PersonConvertor;
import cc.openxiot.product.db.product.ProductEntity;
import cc.openxiot.product.db.product.ProductRepository;
import cc.openxiot.product.db.product.firmware.ProductFirmwareEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareInstanceEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareInstanceMapper;
import cc.openxiot.product.db.product.firmware.ProductFirmwareMapper;
import cn.geekcity.xiot.spec.by.Updater;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmware;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmwareInstance;
import cn.geekcity.xiot.spec.version.GenericVersion;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class ProductFirmwareService {

    @Inject
    ProductRepository repository;

    // ------------------------------------------------------------------
    // 固件（以 name 为 key）
    // ------------------------------------------------------------------

    public void add(String productId, ProductFirmware firmware) {
        ProductEntity product = findProduct(productId);

        if (product.firmwares == null) {
            product.firmwares = new ArrayList<>();
        }

        if (product.findFirmware(firmware.name()) != null) {
            throw new IllegalArgumentException("product firmware already exist");
        }

        product.firmwares.add(ProductFirmwareMapper.toEntity(firmware));

        repository.update(product);
    }

    public void delete(String productId, String name) {
        ProductEntity product = findProduct(productId);

        product.deleteFirmware(name);
        // 级联删除绑定到该固件组的上传 Token
        product.deleteFirmwareUploadTokens(name);
        repository.update(product);
    }

    public void update(String productId, ProductFirmware firmware) {
        ProductEntity product = findProduct(productId);

        ProductFirmwareEntity entity = product.findFirmware(firmware.name());
        if (entity == null) {
            throw new IllegalArgumentException("product firmware not found");
        }

        entity.description = firmware.description();
        if (firmware.type() != null) {
            entity.type = firmware.type().toString();
        }
        entity.updater = PersonConvertor.of(firmware.updater());

        repository.update(product);
    }

    public List<ProductFirmware> list(String productId) {
        ProductEntity product = findProduct(productId);

        return toFirmwares(product.firmwares);
    }

    // ------------------------------------------------------------------
    // 固件实例（以 version.code 为 key，新建时 code 由服务端顺延）
    // ------------------------------------------------------------------

    /** 新增实例，version.code 未指定（前端约定传 0）时顺延为当前最大 code+1。返回带上最终 code 的实例。 */
    public ProductFirmwareInstance addInstance(String productId, String name, ProductFirmwareInstance instance) {
        ProductEntity product = findProduct(productId);

        ProductFirmwareInstance result = addInstance(product, name, instance);

        repository.update(product);

        return result;
    }

    /**
     * 在已查出的 product 上新增实例（仅改内存，不落库；调用方负责 repository.update，
     * 便于与其他字段合并成一次更新）。返回带上最终 code 的实例。
     */
    public ProductFirmwareInstance addInstance(ProductEntity product, String name, ProductFirmwareInstance instance) {
        ProductFirmwareEntity firmware = product.findFirmware(name);
        if (firmware == null) {
            throw new IllegalArgumentException("product firmware not found");
        }

        if (firmware.instances == null) {
            firmware.instances = new ArrayList<>();
        }

        int code = assignCode(instance, firmware.instances);

        if (product.findFirmwareInstance(name, code) != null) {
            throw new IllegalArgumentException("product firmware instance already exist");
        }

        // 入库和返回保持一致：未指定 lifecycle 时按 development 处理
        if (instance.lifecycle() == null || instance.lifecycle() == Lifecycle.UNDEFINED) {
            instance.lifecycle(Lifecycle.DEVELOPMENT);
        }

        firmware.instances.add(ProductFirmwareInstanceMapper.toEntity(instance));

        return instance;
    }

    public void deleteInstance(String productId, String name, int versionCode) {
        ProductEntity product = findProduct(productId);

        product.deleteFirmwareInstance(name, versionCode);
        repository.update(product);
    }

    public void updateInstance(String productId, String name, ProductFirmwareInstance instance) {
        ProductEntity product = findProduct(productId);

        int code = instance.version() == null ? 0 : instance.version().code();
        if (code <= 0) {
            throw new IllegalArgumentException("version.code is empty");
        }

        ProductFirmwareInstanceEntity entity = product.findFirmwareInstance(name, code);
        if (entity == null) {
            throw new IllegalArgumentException("product firmware instance not found");
        }

        product.checkFirmwareInstanceEditable(entity);

        ProductFirmwareInstanceEntity fresh = ProductFirmwareInstanceMapper.toEntity(instance);
        entity.minUpgradeVersionCode = fresh.minUpgradeVersionCode;
        entity.type = fresh.type;
        entity.simple = fresh.simple;
        entity.updater = PersonConvertor.of(instance.updater());

        repository.update(product);
    }

    public List<ProductFirmwareInstance> listInstances(String productId, String name) {
        ProductEntity product = findProduct(productId);

        ProductFirmwareEntity firmware = product.findFirmware(name);
        if (firmware == null) {
            throw new IllegalArgumentException("product firmware not found");
        }

        return toInstances(firmware.instances);
    }

    public void updateInstanceLifecycle(String productId, String name, int versionCode, Lifecycle lifecycle, Updater updater) {
        ProductEntity product = findProduct(productId);

        product.updateFirmwareInstanceLifecycle(name, versionCode, lifecycle, updater);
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

    // 前端创建时统一传 code=0，服务端顺延分配，避免调用方各自维护版本号
    private static int assignCode(ProductFirmwareInstance instance, List<ProductFirmwareInstanceEntity> instances) {
        int code = instance.version() != null ? instance.version().code() : 0;

        if (code <= 0) {
            code = 0;
            if (instances != null) {
                for (ProductFirmwareInstanceEntity entity : instances) {
                    if (entity.version != null && entity.version.code > code) {
                        code = entity.version.code;
                    }
                }
            }
            code++;
        }

        GenericVersion version = instance.version() == null ? new GenericVersion() : instance.version();
        instance.version(version.code(code));

        return code;
    }

    private List<ProductFirmware> toFirmwares(List<ProductFirmwareEntity> entities) {
        if (entities == null) {
            return new ArrayList<>();
        }

        return entities.stream()
                .map(ProductFirmwareMapper::toFirmware)
                .toList();
    }

    private List<ProductFirmwareInstance> toInstances(List<ProductFirmwareInstanceEntity> entities) {
        if (entities == null) {
            return new ArrayList<>();
        }

        return entities.stream()
                .map(ProductFirmwareInstanceMapper::toInstance)
                .toList();
    }
}