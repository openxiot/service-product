package cc.openxiot.product.api.product.firmware;

import cc.openxiot.account.db.history.HistoryRepository;
import cc.openxiot.common.exception.OxException;
import cc.openxiot.common.person.Person;
import cc.openxiot.common.person.PersonConvertor;
import cc.openxiot.common.resource.AbstractResource;
import cc.openxiot.common.response.OxError;
import cc.openxiot.common.response.OxResponse;
import cc.openxiot.common.role.OxRole;
import cc.openxiot.product.db.product.firmware.ProductFirmwareUploadTokenEntity;
import cn.geekcity.xiot.spec.codec.vertx.product.firmware.ProductFirmwareInstanceCodec;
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
import org.jboss.resteasy.plugins.providers.multipart.InputPart;
import org.jboss.resteasy.plugins.providers.multipart.MultipartFormDataInput;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.List;
import java.util.Map;

@Path("/v1/product/firmware/upload-token")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Product Firmware Upload Token", description = "Product Firmware Upload Token API")
@RequestScoped
public class ProductFirmwareUploadTokenResource extends AbstractResource {

    @Inject
    Logger logger;

    @Inject
    ProductFirmwareUploadTokenService service;

    @Inject
    HistoryRepository historyRepository;

    // ------------------------------------------------------------------
    // Token 管理（JWT，前端调用）
    // ------------------------------------------------------------------

    @POST
    @Path("/one")
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    @Operation(summary = "add", description = "add firmware upload token")
    public Response add(JsonObject item) {
        logger.infov("add, {0}", item);

        try {
            String productId = requireProductId(item);
            JsonObject token = requireToken(item);

            String name = token.getString("name");
            String firmwareName = token.getString("firmwareName");
            Date expireTime = parseDate(token.getValue("expireTime"));

            var product = service.findProduct(productId);

            checkManagerPermission(product.basic.organization);

            Person creator = PersonConvertor.of(getCreator(product.basic.organization));

            ProductFirmwareUploadTokenEntity entity = service.create(productId, name, firmwareName, expireTime, creator);

            JsonObject detail = encode(entity);

            historyRepository.addDeveloper(product.basic.organization, getAccountId(), "ADD", "ProductFirmwareUploadToken", detail.toString());

            return OxResponse.ok(detail);
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    @PUT
    @Path("/one")
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    @Operation(summary = "update", description = "update firmware upload token (name, expireTime)")
    public Response update(JsonObject item) {
        logger.infov("update, {0}", item);

        try {
            String productId = requireProductId(item);
            JsonObject token = requireToken(item);

            String id = requireText(token.getString("id"), "id");
            String name = token.getString("name");
            Date expireTime = parseDate(token.getValue("expireTime"));

            var product = service.findProduct(productId);

            checkManagerPermission(product.basic.organization);

            ProductFirmwareUploadTokenEntity entity = service.update(productId, id, name, expireTime);

            JsonObject detail = encode(entity);

            historyRepository.addDeveloper(product.basic.organization, getAccountId(), "UPDATE", "ProductFirmwareUploadToken", detail.toString());

            return OxResponse.ok(detail);
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    @DELETE
    @Path("/one{trailingSlash:/?}")
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    @Operation(summary = "delete", description = "delete firmware upload token")
    public Response delete(
            @QueryParam("productId") String productId,
            @QueryParam("id") String id
    ) {
        logger.infov("delete, {0}/{1}", productId, id);

        try {
            requireProductId(productId);
            requireText(id, "id");

            var product = service.findProduct(productId);

            checkManagerPermission(product.basic.organization);

            service.delete(productId, id);

            historyRepository.addDeveloper(product.basic.organization, getAccountId(), "DELETE", "ProductFirmwareUploadToken", id);

            return OxResponse.ok();
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    // Token 列表回显明文（供复制配置 CI），所以必须有 @RolesAllowed（区别于匿名可读的固件 GET）
    @GET
    @Path("/all")
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    @Operation(summary = "getAll", description = "get firmware upload tokens by productId")
    public Response getAll(
            @QueryParam("productId") String productId
    ) {
        logger.infov("getAll, {0}", productId);

        try {
            requireProductId(productId);

            var product = service.findProduct(productId);

            checkManagerPermission(product.basic.organization);

            List<ProductFirmwareUploadTokenEntity> tokens = service.list(productId);

            JsonArray array = new JsonArray();
            for (ProductFirmwareUploadTokenEntity token : tokens) {
                array.add(encode(token));
            }

            return OxResponse.ok(new JsonObject().put("tokens", array));
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    // ------------------------------------------------------------------
    // Token 上传（CI 调用，不走 JWT；不加 @RolesAllowed，靠 X-Upload-Token 手工校验）
    // ------------------------------------------------------------------

    // 刻意偏离 OxResponse 的「一律 200」信封：本接口返回真实 HTTP 状态码，
    // CI 用 curl -f 靠状态码判定失败，别改回 200 信封。
    @POST
    @Path("/upload")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    @Operation(summary = "upload", description = "upload firmware with upload token")
    public Response upload(
            @HeaderParam("X-Upload-Token") String uploadToken,
            MultipartFormDataInput input
    ) {
        logger.infov("upload");

        String fileName = null;
        InputStream fileStream = null;
        String versionName = null;
        String memo = null;
        String releaseNote = null;
        int minUpgradeVersionCode = 0;

        try {
            Map<String, List<InputPart>> form = input.getFormDataMap();

            InputPart filePart = firstPart(form, "file");
            if (filePart != null) {
                fileName = filePart.getFileName();
                fileStream = filePart.getBody(InputStream.class, null);
            }

            InputPart versionPart = firstPart(form, "versionName");
            if (versionPart != null) {
                versionName = versionPart.getBodyAsString();
            }

            InputPart memoPart = firstPart(form, "memo");
            if (memoPart != null) {
                memo = memoPart.getBodyAsString();
            }

            InputPart releaseNotePart = firstPart(form, "releaseNote");
            if (releaseNotePart != null) {
                releaseNote = releaseNotePart.getBodyAsString();
            }

            InputPart minUpgradePart = firstPart(form, "minUpgradeVersionCode");
            if (minUpgradePart != null) {
                String value = minUpgradePart.getBodyAsString();
                if (value != null && !value.isBlank()) {
                    try {
                        minUpgradeVersionCode = Integer.parseInt(value.trim());
                    } catch (NumberFormatException e) {
                        throw new FirmwareUploadException(400, "minUpgradeVersionCode is invalid");
                    }
                }
            }
        } catch (IOException e) {
            return uploadError(400, "upload body is invalid: " + e.getMessage());
        } catch (FirmwareUploadException e) {
            return uploadError(e.status, e.getMessage());
        }

        try {
            ProductFirmwareUploadTokenService.UploadResult result = service.upload(
                    uploadToken, fileName, fileStream, versionName, memo, releaseNote, minUpgradeVersionCode);

            JsonObject encoded = ProductFirmwareInstanceCodec.encode(result.instance());
            JsonObject encodedSimple = encoded.getJsonObject("simple");
            if (encodedSimple != null) {
                encodedSimple.put("sha256", result.sha256());
                encodedSimple.put("releaseNote", result.releaseNote());
            }
            historyRepository.addDeveloper(result.organizationId(), result.creatorId(), "ADD", "ProductFirmwareInstance",
                    encoded.toString());

            JsonObject data = new JsonObject()
                    .put("version", new JsonObject()
                            .put("name", result.instance().version().name())
                            .put("code", result.instance().version().code()))
                    .put("url", result.instance().simple().url())
                    .put("size", result.instance().simple().size())
                    .put("md5", result.instance().simple().md5())
                    .put("sha256", result.sha256())
                    .put("releaseNote", result.releaseNote())
                    .put("lifecycle", result.instance().lifecycle().toString());

            return OxResponse.ok(data);
        } catch (FirmwareUploadException e) {
            return uploadError(e.status, e.getMessage());
        }
    }

    // ------------------------------------------------------------------

    private static Response uploadError(int status, String message) {
        return Response.status(status)
                .entity(new OxError(message))
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    private static InputPart firstPart(Map<String, List<InputPart>> form, String name) {
        List<InputPart> parts = form == null ? null : form.get(name);
        if (parts == null || parts.isEmpty()) {
            return null;
        }

        return parts.get(0);
    }

    private static JsonObject encode(ProductFirmwareUploadTokenEntity entity) {
        JsonObject object = new JsonObject()
                .put("id", entity.id)
                .put("name", entity.name)
                .put("firmwareName", entity.firmwareName)
                .put("token", entity.token)
                .put("createTime", formatDate(entity.createTime))
                .put("expireTime", formatDate(entity.expireTime))
                .put("lastUsedTime", formatDate(entity.lastUsedTime));

        if (entity.creator != null) {
            object.put("creator", new JsonObject()
                    .put("id", entity.creator.id)
                    .put("name", entity.creator.name)
                    .put("timestamp", formatDate(entity.creator.timestamp)));
        }

        return object;
    }

    private static String formatDate(Date date) {
        return date == null ? null : Instant.ofEpochMilli(date.getTime()).toString();
    }

    // expireTime 兼容 ISO-8601 字符串（前端 Date 序列化）与毫秒时间戳；null/空 = 永不过期
    private static Date parseDate(Object value) {
        if (value == null) {
            return null;
        }

        if (value instanceof Number number) {
            return new Date(number.longValue());
        }

        if (value instanceof Date date) {
            return date;
        }

        String text = value.toString();
        if (text.isBlank()) {
            return null;
        }

        try {
            return Date.from(Instant.parse(text));
        } catch (DateTimeParseException e) {
            try {
                return Date.from(OffsetDateTime.parse(text).toInstant());
            } catch (DateTimeParseException e2) {
                throw new IllegalArgumentException("expireTime is invalid");
            }
        }
    }

    private static JsonObject requireToken(JsonObject item) {
        JsonObject token = item.getJsonObject("token");
        if (token == null) {
            throw new IllegalArgumentException("token is empty");
        }

        return token;
    }

    private static String requireProductId(JsonObject item) {
        return requireProductId(item.getString("productId"));
    }

    private static String requireProductId(String productId) {
        return requireText(productId, "productId");
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is empty");
        }

        return value;
    }
}
