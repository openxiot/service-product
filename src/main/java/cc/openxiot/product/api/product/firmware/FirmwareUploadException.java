package cc.openxiot.product.api.product.firmware;

/**
 * Token 上传固件的异常，携带对应 HTTP 状态码。
 * 上传接口刻意偏离 OxResponse 的「一律 200」信封，以便 CI 用 curl -f 按状态码判失败。
 */
public class FirmwareUploadException extends Exception {

    public final int status;

    public FirmwareUploadException(int status, String message) {
        super(message);
        this.status = status;
    }

    public FirmwareUploadException(int status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }
}
