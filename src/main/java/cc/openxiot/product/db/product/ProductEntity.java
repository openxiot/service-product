package cc.openxiot.product.db.product;

import cc.openxiot.common.person.PersonConvertor;
import cc.openxiot.product.db.product.basic.ProductBasicEntity;
import cc.openxiot.product.db.product.controller.ProductControllerEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareInstanceEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareUploadTokenEntity;
import cc.openxiot.product.db.product.instance.ProductInstanceEntity;
import cc.openxiot.product.db.product.manual.ProductManualEntity;
import cc.openxiot.product.db.product.wizard.ProductWizardEntity;
import cn.geekcity.xiot.spec.by.Updater;
import cn.geekcity.xiot.spec.codec.vertx.instance.DeviceInstanceCodec;
import cn.geekcity.xiot.spec.instance.DeviceInstance;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import io.quarkus.runtime.annotations.RegisterForReflection;
import io.vertx.core.json.JsonObject;
import org.bson.codecs.pojo.annotations.BsonId;
import org.bson.types.ObjectId;

import java.util.List;
import java.util.Objects;

@RegisterForReflection
public class ProductEntity {

    @BsonId
    public ObjectId id;

    public ProductBasicEntity basic;

    public List<ProductInstanceEntity> instances;

    public List<ProductControllerEntity> controllers;

    public ProductWizardEntity wizard;

    public ProductManualEntity manual;

    public List<ProductFirmwareEntity> firmwares;

    // 固件上传 Token（缺省 null，兼容存量产品）
    public List<ProductFirmwareUploadTokenEntity> firmwareUploadTokens;

    public ProductEntity() {
    }

    public ProductInstanceEntity findInstance(int version) {
        if (instances == null) {
            return null;
        }

        for (ProductInstanceEntity instance : instances) {
            if (instance.version == version) {
                return instance;
            }
        }

        return null;
    }

    /** 移除指定版本实例（仅改内存；持久化由调用方经 repository 完成）。 */
    public void deleteInstance(int version) {
        ProductInstanceEntity found = findInstance(version);
        if (found == null) {
            throw new IllegalArgumentException("product instance not found");
        }

        Lifecycle lifecycle = Lifecycle.of(found.lifecycle);

        if (lifecycle == Lifecycle.RELEASED) {
            throw new IllegalArgumentException("product instance is released");
        }

        if (lifecycle == Lifecycle.PREVIEW) {
            throw new IllegalArgumentException("product instance is preview");
        }

        instances.removeIf(entity -> entity.version == version);
    }

    /** 更新实例生命周期（仅改内存；持久化由调用方经 repository 完成）。 */
    public void updateInstanceLifecycle(int version, Lifecycle lifecycle, Updater updater) {
        ProductInstanceEntity found = findInstance(version);
        if (found == null) {
            throw new IllegalArgumentException("product instance not found");
        }

        found.lifecycle = lifecycle.toString();
        found.updater = PersonConvertor.of(updater);

        DeviceInstance instance = DeviceInstanceCodec.decode(new JsonObject(found.content));
        instance.lifecycle(lifecycle);

        found.content = DeviceInstanceCodec.encode(instance).toString();
    }

    public ProductControllerEntity findController(String instance, String category, int versionCode) {
        if (controllers == null) {
            return null;
        }

        for (ProductControllerEntity controller : controllers) {
            if (controller.matches(instance, category, versionCode)) {
                return controller;
            }
        }

        return null;
    }

    /** 移除指定控制页（仅改内存；持久化由调用方经 repository 完成）。 */
    public void deleteController(String instance, String category, int versionCode) {
        ProductControllerEntity found = findController(instance, category, versionCode);
        if (found == null) {
            throw new IllegalArgumentException("product controller not found");
        }

        checkControllerEditable(found);

        controllers.removeIf(entity -> entity.matches(instance, category, versionCode));
    }

    /** 更新控制页生命周期（仅改内存；持久化由调用方经 repository 完成）。 */
    public void updateControllerLifecycle(String instance, String category, int versionCode, Lifecycle lifecycle, Updater updater) {
        ProductControllerEntity found = findController(instance, category, versionCode);
        if (found == null) {
            throw new IllegalArgumentException("product controller not found");
        }

        found.lifecycle = lifecycle.toString();
        found.updater = PersonConvertor.of(updater);
    }

    // 已上线/已提审的控制页不允许改动
    public void checkControllerEditable(ProductControllerEntity controller) {
        Lifecycle lifecycle = Lifecycle.of(controller.lifecycle);

        if (lifecycle == Lifecycle.RELEASED) {
            throw new IllegalArgumentException("product controller is released");
        }

        if (lifecycle == Lifecycle.PREVIEW) {
            throw new IllegalArgumentException("product controller is preview");
        }
    }

    public ProductFirmwareEntity findFirmware(String name) {
        if (firmwares == null) {
            return null;
        }

        for (ProductFirmwareEntity firmware : firmwares) {
            if (Objects.equals(firmware.name, name)) {
                return firmware;
            }
        }

        return null;
    }

    public ProductFirmwareInstanceEntity findFirmwareInstance(String name, int versionCode) {
        ProductFirmwareEntity firmware = findFirmware(name);
        if (firmware == null || firmware.instances == null) {
            return null;
        }

        for (ProductFirmwareInstanceEntity instance : firmware.instances) {
            if (instance.version != null && instance.version.code == versionCode) {
                return instance;
            }
        }

        return null;
    }

    /** 移除指定固件（仅改内存；持久化由调用方经 repository 完成）。 */
    public void deleteFirmware(String name) {
        ProductFirmwareEntity firmware = findFirmware(name);
        if (firmware == null) {
            throw new IllegalArgumentException("product firmware not found");
        }

        if (firmware.instances != null && !firmware.instances.isEmpty()) {
            throw new IllegalArgumentException("product firmware has instances");
        }

        firmwares.removeIf(f -> Objects.equals(f.name, name));
    }

    /** 移除固件下的指定版本实例（仅改内存；持久化由调用方经 repository 完成）。 */
    public void deleteFirmwareInstance(String name, int versionCode) {
        ProductFirmwareInstanceEntity instance = findFirmwareInstance(name, versionCode);
        if (instance == null) {
            throw new IllegalArgumentException("product firmware instance not found");
        }

        checkFirmwareInstanceEditable(instance);

        ProductFirmwareEntity firmware = findFirmware(name);
        firmware.instances.removeIf(i -> i.version != null && i.version.code == versionCode);
    }

    /** 更新固件实例生命周期（仅改内存；持久化由调用方经 repository 完成）。 */
    public void updateFirmwareInstanceLifecycle(String name, int versionCode, Lifecycle lifecycle, Updater updater) {
        ProductFirmwareInstanceEntity instance = findFirmwareInstance(name, versionCode);
        if (instance == null) {
            throw new IllegalArgumentException("product firmware instance not found");
        }

        instance.lifecycle = lifecycle.toString();
        instance.updater = PersonConvertor.of(updater);
    }

    // 已上线/已提审的固件实例不允许改动
    public void checkFirmwareInstanceEditable(ProductFirmwareInstanceEntity instance) {
        Lifecycle lifecycle = Lifecycle.of(instance.lifecycle);

        if (lifecycle == Lifecycle.RELEASED) {
            throw new IllegalArgumentException("product firmware instance is released");
        }

        if (lifecycle == Lifecycle.PREVIEW) {
            throw new IllegalArgumentException("product firmware instance is preview");
        }
    }

    public ProductFirmwareUploadTokenEntity findFirmwareUploadToken(String id) {
        if (firmwareUploadTokens == null) {
            return null;
        }

        for (ProductFirmwareUploadTokenEntity entity : firmwareUploadTokens) {
            if (Objects.equals(entity.id, id)) {
                return entity;
            }
        }

        return null;
    }

    public ProductFirmwareUploadTokenEntity findFirmwareUploadTokenByToken(String token) {
        if (firmwareUploadTokens == null || token == null) {
            return null;
        }

        for (ProductFirmwareUploadTokenEntity entity : firmwareUploadTokens) {
            if (Objects.equals(entity.token, token)) {
                return entity;
            }
        }

        return null;
    }

    /** 移除指定上传 Token（仅改内存；持久化由调用方经 repository 完成）。 */
    public void deleteFirmwareUploadToken(String id) {
        ProductFirmwareUploadTokenEntity found = findFirmwareUploadToken(id);
        if (found == null) {
            throw new IllegalArgumentException("product firmware upload token not found");
        }

        firmwareUploadTokens.removeIf(entity -> Objects.equals(entity.id, id));
    }

    /** 级联移除绑定到指定固件组的全部上传 Token（仅改内存）。 */
    public void deleteFirmwareUploadTokens(String firmwareName) {
        if (firmwareUploadTokens == null) {
            return;
        }

        firmwareUploadTokens.removeIf(entity -> Objects.equals(entity.firmwareName, firmwareName));
    }
}