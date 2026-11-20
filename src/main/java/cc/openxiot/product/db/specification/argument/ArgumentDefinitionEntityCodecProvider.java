package cc.openxiot.product.db.specification.argument;

import jakarta.enterprise.context.ApplicationScoped;
import org.bson.codecs.Codec;
import org.bson.codecs.pojo.PropertyCodecProvider;
import org.bson.codecs.pojo.PropertyCodecRegistry;
import org.bson.codecs.pojo.TypeWithTypeParameters;

/**
 * 向 Quarkus Mongo 的 PojoCodecProvider 注册 {@link ArgumentDefinitionEntityCodec}，
 * 使旧文档中的字符串数组元素也能解码为新模型，避免升级后读取规范失败。
 */
@ApplicationScoped
public class ArgumentDefinitionEntityCodecProvider implements PropertyCodecProvider {

    private static final ArgumentDefinitionEntityCodec CODEC = new ArgumentDefinitionEntityCodec();

    @Override
    @SuppressWarnings("unchecked")
    public <T> Codec<T> get(TypeWithTypeParameters<T> type, PropertyCodecRegistry registry) {
        return type.getType() == ArgumentDefinitionEntity.class ? (Codec<T>) CODEC : null;
    }
}
