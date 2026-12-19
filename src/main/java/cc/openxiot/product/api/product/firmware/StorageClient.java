package cc.openxiot.product.api.product.firmware;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

/**
 * 调用 service-storage 申请上传地址，与前端手动上传固件走同一接口
 * （service-storage StorageResource#getUploadUrl，返回 upload=SAS 地址 / download=公开地址）。
 */
@RegisterRestClient(configKey = "storage-api")
@Path("/storage")
@Produces(MediaType.APPLICATION_JSON)
public interface StorageClient {

    @GET
    @Path("/upload/url")
    StorageUploadResponse getUploadUrl(
            @HeaderParam("Authorization") String authorization,
            @QueryParam("organizationId") String organizationId,
            @QueryParam("classify") String classify,
            @QueryParam("type") String type,
            @QueryParam("filename") String filename
    );
}
