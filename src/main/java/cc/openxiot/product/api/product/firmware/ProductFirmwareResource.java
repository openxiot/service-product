package cc.openxiot.product.api.product.firmware;

import cc.openxiot.account.db.history.HistoryRepository;
import cc.openxiot.common.exception.OxException;
import cc.openxiot.common.resource.AbstractResource;
import cc.openxiot.common.response.OxResponse;
import cc.openxiot.common.role.OxRole;
import cc.openxiot.product.db.product.firmware.ProductFirmwareInstanceEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareInstanceMapper;
import cn.geekcity.xiot.spec.by.Creator;
import cn.geekcity.xiot.spec.by.Updater;
import cn.geekcity.xiot.spec.codec.vertx.product.firmware.ProductFirmwareCodec;
import cn.geekcity.xiot.spec.codec.vertx.product.firmware.ProductFirmwareInstanceCodec;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmware;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmwareInstance;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;

import java.util.List;

@Path("/v1/product/firmware")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Product Firmware", description = "Product Firmware API")
@RequestScoped
public class ProductFirmwareResource extends AbstractResource {

    @Inject
    Logger logger;

    @Inject
    ProductFirmwareService service;

    @Inject
    HistoryRepository historyRepository;

    // ------------------------------------------------------------------
    // 固件（固件名称/固件组）
    // ------------------------------------------------------------------

    @POST
    @Path("/group/one")
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    @Operation(summary = "add", description = "add product firmware")
    public Response add(JsonObject item) {
        logger.infov("add, {0}", item);

        try {
            String productId = requireProductId(item);
            ProductFirmware firmware = decodeFirmware(item);

            requireName(firmware.name());

            var product = service.findProduct(productId);

            checkManagerPermission(product.basic.organization);

            Creator creator = getCreator(product.basic.organization);
            firmware.creator(creator);
            firmware.updater(new Updater().id(creator.id()).name(creator.name()).timestamp(creator.timestamp()));

            service.add(productId, firmware);

            historyRepository.addDeveloper(product.basic.organization, getAccountId(), "ADD", "ProductFirmware", ProductFirmwareCodec.encode(firmware).toString());

            return OxResponse.ok();
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    @DELETE
    // webapp 调用路径带尾部斜杠（/v1/product/firmware/group/one/），用可选斜杠兼容两种写法
    @Path("/group/one{trailingSlash:/?}")
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    public Response delete(
            @QueryParam("productId") String productId,
            @QueryParam("name") String name
    ) {
        logger.infov("delete, {0}/{1}", productId, name);

        try {
            requireProductId(productId);
            name = requireName(name);

            var product = service.findProduct(productId);

            checkManagerPermission(product.basic.organization);

            service.delete(productId, name);

            historyRepository.addDeveloper(product.basic.organization, getAccountId(), "DELETE", "ProductFirmware", name);

            return OxResponse.ok();
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    @PUT
    @Path("/group/one")
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    public Response update(JsonObject item) {
        logger.infov("update, {0}", item);

        try {
            String productId = requireProductId(item);
            ProductFirmware firmware = decodeFirmware(item);

            requireName(firmware.name());

            var product = service.findProduct(productId);

            checkManagerPermission(product.basic.organization);

            firmware.updater(getUpdater(product.basic.organization));

            service.update(productId, firmware);

            historyRepository.addDeveloper(product.basic.organization, getAccountId(), "UPDATE", "ProductFirmware", ProductFirmwareCodec.encode(firmware).toString());

            return OxResponse.ok();
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    @GET
    @Path("/group/all")
    @Operation(summary = "getAll", description = "get product firmwares by productId")
    public Response getAll(
            @QueryParam("productId") String productId
    ) {
        logger.infov("getAll, {0}", productId);

        try {
            List<ProductFirmware> firmwares = service.list(productId);

            JsonObject object = new JsonObject()
                    .put("firmwares", encodeFirmwares(firmwares));

            return OxResponse.ok(object);
        } catch (IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    // 设备 OTA 查询：匿名只读，不加 @RolesAllowed
    @GET
    @Path("/latest")
    @Operation(summary = "latest", description = "get latest released firmware version for device")
    public Response latest(
            @QueryParam("productId") String productId,
            @QueryParam("name") String name,
            @QueryParam("currentVersion") String currentVersion
    ) {
        logger.infov("latest, {0}/{1}/{2}", productId, name, currentVersion);

        try {
            requireProductId(productId);
            requireName(name);
            if (currentVersion == null || currentVersion.isBlank()) {
                throw new IllegalArgumentException("currentVersion is empty");
            }

            ProductFirmwareService.LatestFirmware latest = service.latest(productId, name, currentVersion);

            JsonObject object = new JsonObject()
                    .put("hasUpdate", latest.hasUpdate());

            if (latest.hasUpdate() == 1) {
                object.put("newVersion", latest.newVersion())
                        .put("newVersionCode", latest.newVersionCode())
                        .put("url", latest.url())
                        .put("size", latest.size())
                        .put("md5", latest.md5())
                        .put("sha256", latest.sha256())
                        .put("memo", latest.memo())
                        .put("releaseNote", latest.releaseNote())
                        .put("minUpgradeVersionCode", latest.minUpgradeVersionCode());
            }

            return OxResponse.ok(object);
        } catch (IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    // ------------------------------------------------------------------
    // 固件版本（固件组下的具体版本）
    // ------------------------------------------------------------------

    @POST
    @Path("/version/one")
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    @Operation(summary = "addInstance", description = "add product firmware instance")
    public Response addInstance(JsonObject item) {
        logger.infov("addInstance, {0}", item);

        try {
            String productId = requireProductId(item);
            String name = requireName(item.getString("name"));
            ProductFirmwareInstance instance = decodeInstance(item);
            String sha256 = decodeSha256(item);
            String releaseNote = decodeSimpleReleaseNote(item);

            var product = service.findProduct(productId);

            checkManagerPermission(product.basic.organization);

            Creator creator = getCreator(product.basic.organization);
            instance.creator(creator);
            instance.updater(new Updater().id(creator.id()).name(creator.name()).timestamp(creator.timestamp()));

            instance = service.addInstance(productId, name, instance, sha256, releaseNote);

            JsonObject encoded = encodeInstance(instance, sha256, releaseNote);
            historyRepository.addDeveloper(product.basic.organization, getAccountId(), "ADD", "ProductFirmwareInstance", encoded.toString());

            return OxResponse.ok(encoded);
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    @DELETE
    @Path("/version/one")
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    public Response deleteInstance(
            @QueryParam("productId") String productId,
            @QueryParam("name") String name,
            @QueryParam("versionCode") int versionCode
    ) {
        logger.infov("deleteInstance, {0}/{1}/{2}", productId, name, versionCode);

        try {
            requireProductId(productId);
            name = requireName(name);

            if (versionCode <= 0) {
                throw new IllegalArgumentException("versionCode is empty");
            }

            var product = service.findProduct(productId);

            checkManagerPermission(product.basic.organization);

            service.deleteInstance(productId, name, versionCode);

            historyRepository.addDeveloper(product.basic.organization, getAccountId(), "DELETE", "ProductFirmwareInstance", name + "/" + versionCode);

            return OxResponse.ok();
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    @PUT
    @Path("/version/one")
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    public Response updateInstance(JsonObject item) {
        logger.infov("updateInstance, {0}", item);

        try {
            String productId = requireProductId(item);
            String name = requireName(item.getString("name"));
            ProductFirmwareInstance instance = decodeInstance(item);
            String sha256 = decodeSha256(item);
            String releaseNote = decodeSimpleReleaseNote(item);

            var product = service.findProduct(productId);

            checkManagerPermission(product.basic.organization);

            instance.updater(getUpdater(product.basic.organization));

            service.updateInstance(productId, name, instance, sha256, releaseNote);

            historyRepository.addDeveloper(product.basic.organization, getAccountId(), "UPDATE", "ProductFirmwareInstance", encodeInstance(instance, sha256, releaseNote).toString());

            return OxResponse.ok();
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    @GET
    @Path("/version/all")
    @Operation(summary = "getAllInstances", description = "get product firmware instances by productId and firmware name")
    public Response getAllInstances(
            @QueryParam("productId") String productId,
            @QueryParam("name") String name
    ) {
        logger.infov("getAllInstances, {0}/{1}", productId, name);

        try {
            requireProductId(productId);
            name = requireName(name);

            List<ProductFirmwareInstanceEntity> instances = service.listInstanceEntities(productId, name);

            // 前端按 响应.data[firmwareName] 取列表，所以 key 用固件名
            JsonObject object = new JsonObject()
                    .put(name, encodeInstanceEntities(instances));

            return OxResponse.ok(object);
        } catch (IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    @PUT
    @Path("/version/lifecycle/{lifecycle}")
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    public Response updateInstanceLifecycle(
            @PathParam("lifecycle") String lifecycle,
            JsonObject item
    ) {
        logger.infov("updateInstanceLifecycle, {0} => {1}", item, lifecycle);

        try {
            String productId = requireProductId(item);
            String name = requireName(item.getString("name"));
            int versionCode = requireVersionCode(item.getJsonObject("version"));

            var product = service.findProduct(productId);

            checkManagerPermission(product.basic.organization);

            Updater updater = getUpdater(product.basic.organization);

            service.updateInstanceLifecycle(productId, name, versionCode, Lifecycle.of(lifecycle), updater);

            JsonObject detail = new JsonObject()
                    .put("productId", productId)
                    .put("name", name)
                    .put("versionCode", versionCode)
                    .put("lifecycle", lifecycle);

            historyRepository.addDeveloper(product.basic.organization, getAccountId(), "UPDATE", "ProductFirmwareInstance.Lifecycle", detail.toString());

            return OxResponse.ok();
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    // ------------------------------------------------------------------

    // ProductFirmwareInstanceCodec 对 version / simple / type 没有空值保护，
    // 缺字段会在 decode 时抛 NPE，这里先补默认值再解码
    private static ProductFirmwareInstance decodeInstance(JsonObject item) {
        JsonObject instance = item.getJsonObject("instance");
        if (instance == null) {
            throw new IllegalArgumentException("instance is empty");
        }

        if (instance.getJsonObject("version") == null) {
            throw new IllegalArgumentException("instance.version is empty");
        }

        if (instance.getJsonObject("simple") == null) {
            instance = instance.copy().put("simple", new JsonObject());
        }

        if (instance.getString("type") == null) {
            instance = instance.copy().put("type", "simple");
        }

        return ProductFirmwareInstanceCodec.decode(instance);
    }

    // 同理，firmware 缺 type 会让 ProductFirmwareCodec decode 时 NPE
    private static ProductFirmware decodeFirmware(JsonObject item) {
        JsonObject firmware = item.getJsonObject("firmware");
        if (firmware == null) {
            throw new IllegalArgumentException("firmware is empty");
        }

        if (firmware.getString("type") == null) {
            firmware = firmware.copy().put("type", "simple");
        }

        return ProductFirmwareCodec.decode(firmware);
    }

    private static JsonArray encodeFirmwares(List<ProductFirmware> firmwares) {
        JsonArray array = new JsonArray();

        for (ProductFirmware firmware : firmwares) {
            array.add(ProductFirmwareCodec.encode(firmware));
        }

        return array;
    }

    private static JsonArray encodeInstanceEntities(List<ProductFirmwareInstanceEntity> entities) {
        JsonArray array = new JsonArray();

        for (ProductFirmwareInstanceEntity entity : entities) {
            ProductFirmwareInstance instance = ProductFirmwareInstanceMapper.toInstance(entity);
            JsonObject encoded = ProductFirmwareInstanceCodec.encode(instance);
            if (entity.simple != null) {
                putSimpleField(encoded, "sha256", entity.simple.sha256);
                putSimpleField(encoded, "releaseNote", entity.simple.releaseNote);
            }
            array.add(encoded);
        }

        return array;
    }

    private static JsonObject encodeInstance(ProductFirmwareInstance instance, String sha256, String releaseNote) {
        JsonObject encoded = ProductFirmwareInstanceCodec.encode(instance);
        putSimpleField(encoded, "sha256", sha256);
        putSimpleField(encoded, "releaseNote", releaseNote);
        return encoded;
    }

    private static void putSimpleField(JsonObject encoded, String field, String value) {
        JsonObject simple = encoded.getJsonObject("simple");
        if (simple != null) {
            simple.put(field, value);
        }
    }

    private static String decodeSha256(JsonObject item) {
        return decodeSimpleField(item, "sha256");
    }

    private static String decodeSimpleReleaseNote(JsonObject item) {
        return decodeSimpleField(item, "releaseNote");
    }

    private static String decodeSimpleField(JsonObject item, String field) {
        JsonObject instance = item.getJsonObject("instance");
        if (instance == null) {
            return null;
        }

        JsonObject simple = instance.getJsonObject("simple");
        return simple == null ? null : simple.getString(field);
    }

    private static int requireVersionCode(JsonObject version) {
        if (version == null || version.getInteger("code") == null) {
            throw new IllegalArgumentException("version.code is empty");
        }

        return version.getInteger("code");
    }

    private static String requireProductId(String productId) {
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException("productId is empty");
        }

        return productId;
    }

    private static String requireProductId(JsonObject item) {
        return requireProductId(item.getString("productId"));
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is empty");
        }

        return name;
    }
}