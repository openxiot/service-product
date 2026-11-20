package cc.openxiot.product.db.specification.argument;

import org.bson.BsonReader;
import org.bson.BsonType;
import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecConfigurationException;

/**
 * 兼容两种存储形态：
 * <ul>
 *     <li>文档 {property, minRepeat, maxRepeat}（新数据）</li>
 *     <li>字符串属性名（历史数据，repeat 视为 [1,1]）</li>
 * </ul>
 */
public class ArgumentDefinitionEntityCodec implements Codec<ArgumentDefinitionEntity> {

    @Override
    public ArgumentDefinitionEntity decode(BsonReader reader, DecoderContext decoderContext) {
        BsonType current = reader.getCurrentBsonType();

        // 历史数据：数组元素只是属性名
        if (current == BsonType.STRING) {
            return new ArgumentDefinitionEntity(reader.readString());
        }

        if (current != BsonType.DOCUMENT) {
            throw new CodecConfigurationException(
                    "Unsupported BSON type for ArgumentDefinitionEntity: " + current);
        }

        ArgumentDefinitionEntity entity = new ArgumentDefinitionEntity();
        reader.readStartDocument();
        while (reader.readBsonType() != BsonType.END_OF_DOCUMENT) {
            String name = reader.readName();
            switch (name) {
                case "property":
                    entity.type = reader.readString();
                    break;
                case "minRepeat":
                    entity.minRepeat = reader.readInt32();
                    break;
                case "maxRepeat":
                    entity.maxRepeat = reader.readInt32();
                    break;
                default:
                    reader.skipValue();
                    break;
            }
        }
        reader.readEndDocument();
        return entity;
    }

    @Override
    public void encode(BsonWriter writer, ArgumentDefinitionEntity value, EncoderContext encoderContext) {
        writer.writeStartDocument();
        writer.writeString("property", value.type);
        writer.writeInt32("minRepeat", value.minRepeat);
        writer.writeInt32("maxRepeat", value.maxRepeat);
        writer.writeEndDocument();
    }

    @Override
    public Class<ArgumentDefinitionEntity> getEncoderClass() {
        return ArgumentDefinitionEntity.class;
    }
}
