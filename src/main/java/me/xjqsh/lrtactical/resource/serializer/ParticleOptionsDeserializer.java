package me.xjqsh.lrtactical.resource.serializer;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;

import java.lang.reflect.Type;

/**
 * 上游同名类：index 里的粒子字段（{@code tail_particles}、{@code cloud.particles}）按
 * {@code /particle} 命令的语法解析，例如 {@code "minecraft:flame"}。
 *
 * <p>只用内置注册表（{@code fromRegistryOfRegistries}），所以服务端加载与客户端解析同步过来的
 * index 时结果一致；写 {@code null} 表示不要粒子（Gson 对 null 不调用本类）。
 */
public class ParticleOptionsDeserializer implements JsonDeserializer<ParticleOptions> {
    @Override
    public ParticleOptions deserialize(JsonElement ele, Type type, JsonDeserializationContext ctx) throws JsonParseException {
        if (ele.isJsonPrimitive() && ele.getAsJsonPrimitive().isString()) {
            String particle = ele.getAsString();
            try {
                return ParticleArgument.readParticle(new StringReader(particle),
                        RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
            } catch (CommandSyntaxException e) {
                throw new JsonParseException("Can't parse particle type: " + particle, e);
            }
        }
        throw new JsonParseException("Expected a string for particle type, but found: " + ele);
    }
}
