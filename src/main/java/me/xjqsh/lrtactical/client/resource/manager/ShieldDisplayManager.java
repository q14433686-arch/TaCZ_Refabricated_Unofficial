package me.xjqsh.lrtactical.client.resource.manager;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.tacz.guns.GunMod;
import com.tacz.guns.resource.manager.JsonDataManager;
import me.xjqsh.lrtactical.client.resource.display.ShieldDisplayInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.Collection;
import java.util.Map;

/**
 * 加载 {@code assets/<ns>/display/shield/*.json}（上游只有 {@code lrtactical:flash_shield}）。
 * 设计与 {@link ConsumableDisplayManager} 完全一致，说明见该类注释。
 */
public class ShieldDisplayManager extends JsonDataManager<ShieldDisplayInstance> {
    public ShieldDisplayManager(Gson pGson) {
        super(null, pGson, "display/shield", "LrShieldDisplay");
    }

    /**
     * @see MeleeDisplayManager#getFabricDependencies()
     */
    @Override
    public Collection<Identifier> getFabricDependencies() {
        return me.xjqsh.lrtactical.client.resource.LrClientAssetsManager.taczAssetDependencies();
    }

    @Override
    protected void apply(Map<Identifier, JsonElement> pObject, ResourceManager pResourceManager, ProfilerFiller pProfiler) {
        dataMap.clear();
        for (Map.Entry<Identifier, JsonElement> entry : pObject.entrySet()) {
            Identifier id = entry.getKey();
            try {
                var pojo = getGson().fromJson(entry.getValue(), ShieldDisplayInstance.ShieldDisplay.class);
                dataMap.put(id, ShieldDisplayInstance.create(pojo, id));
            } catch (JsonParseException | IllegalArgumentException e) {
                GunMod.LOGGER.error(getMarker(), "Failed to load display file {}", id, e);
            }
        }
    }
}
