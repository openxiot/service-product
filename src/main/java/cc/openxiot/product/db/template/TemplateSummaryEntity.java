package cc.openxiot.product.db.template;

import io.quarkus.runtime.annotations.RegisterForReflection;
import org.bson.codecs.pojo.annotations.BsonProperty;

import java.util.Map;

@RegisterForReflection
 public class TemplateSummaryEntity {
    @BsonProperty("_id")
    public String type;
    public String ns;
    public String name;
    public String organization;
    public String model;
    public int version;
    public String lifecycle;
    public Map<String, String> description;
}
