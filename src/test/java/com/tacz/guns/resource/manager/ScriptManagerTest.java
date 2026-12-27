package com.tacz.guns.resource.manager;

import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import org.junit.jupiter.api.Test;
import org.luaj.vm2.LuaTable;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Gun pack scripts may only require other gun pack scripts (TACZ 1.2.0-hotfix2). */
class ScriptManagerTest {
    @Test
    void requireResolvesOtherPackScripts() {
        var manager = load(Map.of(
                "a:base", "return { value = 7 }",
                "b:user", "local base = require('a_base') return { value = base.value + string.len('ab') }"));
        assertEquals(9, script(manager, "b:user").get("value").toint());
    }

    @Test
    void requireCannotLoadJavaClasses() {
        // PackageLib's java_searcher would instantiate this class from the classpath.
        var manager = load(Map.of("a:evil", "return { lib = require('org.luaj.vm2.lib.jse.LuajavaLib') }"));
        assertNull(script(manager, "a:evil"));
    }

    @Test
    void dynamicLoadersAndPackageAreAbsent() {
        var manager = load(Map.of("a:probe",
                "return { found = package or load or loadfile or dofile or luajava or io or os }"));
        assertTrue(script(manager, "a:probe").get("found").isnil());
    }

    @Test
    void oneBrokenScriptDoesNotStopTheOthers() {
        var manager = load(Map.of("a:broken", "error('boom')", "a:good", "return { ok = true }"));
        assertNull(script(manager, "a:broken"));
        assertTrue(script(manager, "a:good").get("ok").toboolean());
    }

    @Test
    void requireLoopFailsWithoutOverflow() {
        var manager = load(Map.of("a:x", "return require('a_y')", "a:y", "return require('a_x')"));
        assertNull(script(manager, "a:x"));
        assertNull(script(manager, "a:y"));
    }

    private static LuaTable script(ScriptManager manager, String id) {
        return manager.getScript(Identifier.parse(id));
    }

    private static ScriptManager load(Map<String, String> sources) {
        Map<Identifier, Resource> files = new HashMap<>();
        sources.forEach((id, text) -> files.put(Identifier.parse(id).withPath(path -> "scripts/" + path + ".lua"),
                new Resource(null, () -> new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)))));
        var resources = new MapResources(files);
        var manager = new ScriptManager(new FileToIdConverter("scripts", ".lua"), null);
        manager.apply(manager.prepare(resources, InactiveProfiler.INSTANCE), resources, InactiveProfiler.INSTANCE);
        return manager;
    }

    private record MapResources(Map<Identifier, Resource> files) implements ResourceManager {
        @Override
        public java.util.Set<String> getNamespaces() {
            return files.keySet().stream().map(Identifier::getNamespace).collect(java.util.stream.Collectors.toSet());
        }

        @Override
        public List<Resource> getResourceStack(Identifier id) {
            return getResource(id).stream().toList();
        }

        @Override
        public Map<Identifier, Resource> listResources(String directory, java.util.function.Predicate<Identifier> filter) {
            Map<Identifier, Resource> found = new HashMap<>();
            files.forEach((id, resource) -> {
                if (id.getPath().startsWith(directory + "/") && filter.test(id)) found.put(id, resource);
            });
            return found;
        }

        @Override
        public Map<Identifier, List<Resource>> listResourceStacks(String directory, java.util.function.Predicate<Identifier> filter) {
            Map<Identifier, List<Resource>> found = new HashMap<>();
            listResources(directory, filter).forEach((id, resource) -> found.put(id, List.of(resource)));
            return found;
        }

        @Override
        public Stream<PackResources> listPacks() {
            return Stream.empty();
        }

        @Override
        public Optional<Resource> getResource(Identifier id) {
            return Optional.ofNullable(files.get(id));
        }
    }
}
