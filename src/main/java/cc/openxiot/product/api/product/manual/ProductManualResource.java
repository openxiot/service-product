package cc.openxiot.product.api.product.manual;

import cc.openxiot.account.db.history.HistoryRepository;
import cc.openxiot.common.exception.OxException;
import cc.openxiot.common.resource.AbstractResource;
import cc.openxiot.common.response.OxResponse;
import cc.openxiot.common.role.OxRole;
import cn.geekcity.xiot.spec.by.Creator;
import cn.geekcity.xiot.spec.by.Updater;
import cn.geekcity.xiot.spec.codec.vertx.product.manual.ProductManualCodec;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import cn.geekcity.xiot.spec.product.manual.ProductManual;
import io.vertx.core.json.JsonObject;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;

@Path("/v1/product/manual")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Product Manual", description = "Product Manual API")
@RequestScoped
public class ProductManualResource extends AbstractResource {

    @Inject
    Logger logger;

    @Inject
    ProductManualService service;

    @Inject
    HistoryRepository historyRepository;

    @PUT
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    public Response update(JsonObject item) {
        logger.infov("update, {0}", item);

        try {
            String productId = requireProductId(item);
            ProductManual manual = ProductManualCodec.decode(item.getJsonObject("manual"));

            var product = service.findProduct(productId);
            boolean created = product.manual == null;

            checkManagerPermission(product.basic.organization);

            Creator creator = created ? getCreator(product.basic.organization) : null;
            Updater updater = getUpdater(product.basic.organization);

            service.update(productId, manual, creator, updater);

            historyRepository.addDeveloper(product.basic.organization, getAccountId(), created ? "ADD" : "UPDATE", "ProductManual", item.toString());

            return OxResponse.ok();
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    @GET
    public Response get(
            @QueryParam("productId") String productId
    ) {
        logger.infov("get, {0}", productId);

        try {
            ProductManual manual = service.findById(productId);

            return OxResponse.ok(ProductManualCodec.encode(manual));
        } catch (IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    @PUT
    @Path("/lifecycle/{lifecycle}")
    @RolesAllowed({OxRole.DEVELOPER, OxRole.OPERATOR, OxRole.ADMIN})
    public Response updateLifecycle(
            @PathParam("lifecycle") String lifecycle,
            JsonObject item
    ) {
        logger.infov("updateLifecycle, {0} => {1}", item, lifecycle);

        try {
            String productId = requireProductId(item);

            var product = service.findProduct(productId);

            checkManagerPermission(product.basic.organization);

            Updater updater = getUpdater(product.basic.organization);

            service.updateLifecycle(productId, Lifecycle.of(lifecycle), updater);

            historyRepository.addDeveloper(product.basic.organization, getAccountId(), "UPDATE", "ProductManual.Lifecycle", item.toString());

            return OxResponse.ok();
        } catch (OxException | IllegalArgumentException e) {
            return OxResponse.error(e);
        }
    }

    private static String requireProductId(JsonObject item) {
        String productId = item.getString("productId");
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException("productId is empty");
        }

        return productId;
    }
}