package com.tacz.guns.client.particle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;

/** Pack reloads have no Brigadier command source. Decode the particle's own options codec instead. */
public final class PackParticleParser {
    private PackParticleParser() {}

    public static ParticleOptions parse(String value) throws CommandSyntaxException {
        return parse(value, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
    }

    public static ParticleOptions parse(String value, HolderGetter.Provider registries) throws CommandSyntaxException {
        var reader = new StringReader(value.trim());
        var id = Identifier.read(reader);
        var type = BuiltInRegistries.PARTICLE_TYPE.getValue(id);
        if (type == null) throw ParticleArgument.ERROR_UNKNOWN_PARTICLE.createWithContext(reader, id);
        reader.skipWhitespace();
        var options = reader.canRead() ? TagParser.parseCompoundFully(reader.getRemaining()) : new CompoundTag();
        return type.codec().codec().parse(registries.createSerializationContext(NbtOps.INSTANCE), options)
                .getOrThrow(ParticleArgument.ERROR_INVALID_OPTIONS::create);
    }
}
