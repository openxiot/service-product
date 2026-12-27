package cc.openxiot.product.api.product.firmware;

import cc.openxiot.common.person.PersonConvertor;
import cc.openxiot.product.db.product.ProductEntity;
import cc.openxiot.product.db.product.ProductRepository;
import cc.openxiot.product.db.product.firmware.ProductFirmwareEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareInstanceEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareInstanceMapper;
import cc.openxiot.product.db.product.firmware.ProductFirmwareMapper;
import cc.openxiot.product.db.product.firmware.ProductFirmwareSimpleEntity;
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
import java.util.Objects;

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
        return addInstance(productId, name, instance, null);
    }

    public ProductFirmwareInstance addInstance(String productId, String name, ProductFirmwareInstance instance, String sha256) {
        ProductEntity product = findProduct(productId);

        ProductFirmwareInstance result = addInstance(product, name, instance, sha256);

        repository.update(product);

        return result;
    }

    /**
     * 在已查出的 product 上新增实例（仅改内存，不落库；调用方负责 repository.update，
     * 便于与其他字段合并成一次更新）。返回带上最终 code 的实例。
     */
    public ProductFirmwareInstance addInstance(ProductEntity product, String name, ProductFirmwareInstance instance) {
        return addInstance(product, name, instance, null);
    }

    public ProductFirmwareInstance addInstance(ProductEntity product, String name, ProductFirmwareInstance instance, String sha256) {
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

        firmware.instances.add(ProductFirmwareInstanceMapper.toEntity(instance, sha256));

        return instance;
    }

    public void deleteInstance(String productId, String name, int versionCode) {
        ProductEntity product = findProduct(productId);

        product.deleteFirmwareInstance(name, versionCode);
        repository.update(product);
    }

    public void updateInstance(String productId, String name, ProductFirmwareInstance instance) {
        updateInstance(productId, name, instance, null);
    }

    public void updateInstance(String productId, String name, ProductFirmwareInstance instance, String sha256) {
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

        ProductFirmwareInstanceEntity fresh = ProductFirmwareInstanceMapper.toEntity(instance, sha256);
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

    public List<ProductFirmwareInstanceEntity> listInstanceEntities(String productId, String name) {
        ProductEntity product = findProduct(productId);

        ProductFirmwareEntity firmware = product.findFirmware(name);
        if (firmware == null) {
            throw new IllegalArgumentException("product firmware not found");
        }

        if (firmware.instances == null) {
            return List.of();
        }

        return firmware.instances;
    }

    public void updateInstanceLifecycle(String productId, String name, int versionCode, Lifecycle lifecycle, Updater updater) {
        ProductEntity product = findProduct(productId);

        product.updateFirmwareInstanceLifecycle(name, versionCode, lifecycle, updater);
        repository.update(product);
    }

    // ------------------------------------------------------------------
    // 设备 OTA 查询（匿名）：按产品 + 当前版本名返回最新可升级的已发布版本
    // ------------------------------------------------------------------

    /**
     * 查询最新可升级版本：
     * <ul>
     *   <li>只考虑 {@code lifecycle=released} 且 {@code type=simple} 的实例；</li>
     *   <li>若 {@code currentVersion} 能匹配某个固件组下的版本名，以该固件组为范围，
     *       并用匹配实例的 {@code version.code} 作为当前版本 code（多固件组/多芯片产品避免串组）；</li>
     *   <li>若匹配不到当前版本，则在产品全部固件组中取 {@code version.code} 最大的已发布版本；</li>
     *   <li>当前版本 code 已知时，还要求 {@code code > 当前 code} 且 {@code 当前 code >= minUpgradeVersionCode}；</li>
     *   <li>无可用升级时返回 {@code hasUpdate=0}，其余字段为空。</li>
     * </ul>
     */
    public LatestFirmware latest(String productId, String currentVersion) {
        if (currentVersion == null || currentVersion.isBlank()) {
            throw new IllegalArgumentException("currentVersion is empty");
        }

        ProductEntity product = findProduct(productId);

        ProductFirmwareEntity currentGroup = findFirmwareByVersionName(product, currentVersion);
        int currentCode = findVersionCode(currentGroup, currentVersion);
        boolean knownCurrent = currentGroup != null && currentCode > 0;

        List<ProductFirmwareEntity> groups;
        if (currentGroup != null) {
            groups = List.of(currentGroup);
        } else if (product.firmwares == null) {
            groups = List.of();
        } else {
            groups = product.firmwares;
        }

        ProductFirmwareInstanceEntity candidate = null;
        for (ProductFirmwareEntity firmware : groups) {
            if (firmware == null || firmware.instances == null) {
                continue;
            }
            for (ProductFirmwareInstanceEntity instance : firmware.instances) {
                if (!isReleasedSimple(instance)) {
                    continue;
                }

                if (knownCurrent) {
                    if (instance.version.code <= currentCode) {
                        continue;
                    }
                    if (currentCode < instance.minUpgradeVersionCode) {
                        continue;
                    }
                } else if (Objects.equals(instance.version.name, currentVersion)) {
                    continue;
                }

                if (candidate == null || instance.version.code > candidate.version.code) {
                    candidate = instance;
                }
            }
        }

        if (candidate == null) {
            return LatestFirmware.none();
        }

        ProductFirmwareSimpleEntity simple = candidate.simple;
        return new LatestFirmware(
                1,
                candidate.version.name,
                candidate.version.code,
                simple.url,
                simple.size,
                simple.md5,
                simple.sha256,
                simple.memo,
                candidate.minUpgradeVersionCode);
    }

    // 优先匹配“已发布 simple 实例”的版本名；没有时再退到任意同名版本，避免同名不同固件组时选错
    private static ProductFirmwareEntity findFirmwareByVersionName(ProductEntity product, String versionName) {
        if (product.firmwares == null) {
            return null;
        }

        ProductFirmwareEntity fallback = null;
        for (ProductFirmwareEntity firmware : product.firmwares) {
            if (firmware == null || firmware.instances == null) {
                continue;
            }
            for (ProductFirmwareInstanceEntity instance : firmware.instances) {
                if (instance == null || instance.version == null
                        || !Objects.equals(instance.version.name, versionName)) {
                    continue;
                }
                if (isReleasedSimple(instance)) {
                    return firmware;
                }
                if (fallback == null) {
                    fallback = firmware;
                }
            }
        }

        return fallback;
    }

    private static int findVersionCode(ProductFirmwareEntity firmware, String versionName) {
        if (firmware == null || firmware.instances == null) {
            return 0;
        }

        for (ProductFirmwareInstanceEntity instance : firmware.instances) {
            if (instance != null && instance.version != null
                    && Objects.equals(instance.version.name, versionName)) {
                return instance.version.code;
            }
        }

        return 0;
    }

    private static boolean isReleasedSimple(ProductFirmwareInstanceEntity instance) {
        if (instance == null || instance.version == null || instance.version.code <= 0 || instance.simple == null) {
            return false;
        }

        if (Lifecycle.of(instance.lifecycle) != Lifecycle.RELEASED) {
            return false;
        }

        // 历史数据缺 type 时按 simple 处理（与 Mapper 兜底一致）
        return instance.type == null || ProductFirmware.Type.SIMPLE.toString().equals(instance.type);
    }

    public record LatestFirmware(
            int hasUpdate,
            String newVersion,
            int newVersionCode,
            String url,
            Long size,
            String md5,
            String sha256,
            String memo,
            int minUpgradeVersionCode) {

        public static LatestFirmware none() {
            return new LatestFirmware(0, null, 0, null, null, null, null, null, 0);
        }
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