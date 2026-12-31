package dev.riserecode;

import com.mojang.blaze3d.platform.NativeImage;
import dev.riserecode.event.PacketEvent;
import dev.riserecode.map.WaypointEditScreen;
import dev.riserecode.map.WaypointManagerScreen;
import dev.riserecode.map.WorldMapScreen;
import dev.riserecode.module.Module;
import dev.riserecode.module.modules.*;
import dev.riserecode.setting.Setting;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;

/** Real-client behavior of the combat, placement and Xray modules and of creating and hiding waypoints. */
public final class NewModulesIntegrationTest {
    private static int checks;
    /** Position packets sent by the last attack itself, without vanilla's regular ones. */
    private static volatile int sent;
    private static final ConcurrentLinkedQueue<Integer> uses = new ConcurrentLinkedQueue<>(), hops = new ConcurrentLinkedQueue<>();
    private static void check(boolean ok, String message) { checks++; if (!ok) { throw new AssertionError(message); } }
    private static <M extends Module> M module(Class<M> type) { return Client.INSTANCE.getModuleManager().getByClass(type).orElseThrow(); }
    @SuppressWarnings("unchecked")
    private static <T> void set(Module module, String name, T value) {
        ((Setting<T>) module.getSettings().stream().filter(setting -> setting.getName().equals(name)).findFirst().orElseThrow()).setValue(value);
    }
    private static void enable(ClientGameTestContext c, Module module, boolean on) { c.runOnClient(mc -> Client.INSTANCE.getModuleManager().setEnabled(module, on)); }
    private static LivingEntity mob(Minecraft mc) {
        for (var entity : mc.level.entitiesForRendering()) { if (entity instanceof LivingEntity living && !(entity instanceof Player) && living.isAlive()) { return living; } }
        return null;
    }

    public static void run(ClientGameTestContext c) {
        c.waitFor(mc -> Client.INSTANCE.isInitialized() && Client.INSTANCE.resourcesReady() && mc.gui.overlay() == null, 1200);
        c.runOnClient(mc -> { Client.INSTANCE.getModuleManager().disableAll(); mc.options.pauseOnLostFocus = false; mc.gui.setScreen(null); });
        var packets = Client.INSTANCE.getEventBus().subscribe(PacketEvent.Send.class, -300, false, event -> {
            var player = Minecraft.getInstance().player;
            if (player == null) { return; }
            if (event.getPacket() instanceof ServerboundUseItemOnPacket) { uses.add(player.tickCount); }
            if (event.getPacket() instanceof ServerboundMovePlayerPacket.Pos) { hops.add(player.tickCount); }
        });
        try (var world = c.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            for (String command : List.of("gamemode creative @a", "time set noon", "weather clear", "gamerule spawn_mobs false", "difficulty easy", "tp @a 0.5 -60 0.5 0 0")) { server.runCommand(command); }
            c.waitTicks(20);
            c.runOnClient(mc -> mc.player.getAbilities().flying = false);
            classification();
            // Every section is independent, so -PnewModulesPart=xray,bow can split them over several clients.
            var sections = new java.util.LinkedHashMap<String, Runnable>();
            sections.put("xray", () -> xray(c, server::runCommand)); sections.put("aim", () -> aim(c, server::runCommand)); sections.put("bow", () -> bow(c, server::runCommand));
            sections.put("melee", () -> melee(c, server::runCommand)); sections.put("placement", () -> placement(c, server::runCommand)); sections.put("waypoints", () -> waypoints(c, server::runCommand));
            sections.put("fire", () -> fire(c, server::runCommand)); sections.put("menus", () -> menus(c)); sections.put("monument", () -> monument(c, server::runCommand));
            var wanted = List.of(System.getProperty("riserecode.newModulesPart", String.join(",", sections.keySet())).split(","));
            check(sections.keySet().containsAll(wanted), "known sections: " + sections.keySet());
            for (String name : wanted) { clean(c, server::runCommand); sections.get(name).run(); Client.INSTANCE.getLogger().info("Section {} passed", name); }
        } finally { packets.close(); }
        Client.INSTANCE.getLogger().info("New module checks passed ({} assertions)", checks);
    }
    /** Every section starts at the same spot in an empty field, whatever the one before it left behind. */
    private static void clean(ClientGameTestContext c, java.util.function.Consumer<String> server) {
        for (String command : List.of("gamemode creative @a", "clear @a", "effect clear @a", "kill @e[type=!player]", "fill -20 -60 -20 20 -50 20 minecraft:air", "fill -20 -61 -20 20 -61 20 minecraft:grass_block", "tp @a 0.5 -60 0.5 0 0")) { server.accept(command); }
        c.waitTicks(15); c.runOnClient(mc -> { mc.gui.setScreen(null); mc.player.getAbilities().flying = false; mc.player.setYRot(0); mc.player.setXRot(0); }); c.waitTicks(3);
    }
    private static void classification() {
        for (var type : List.of(ReachModule.class, CriticalsModule.class, MaceAssistModule.class, CageModule.class, AirPlaceModule.class)) {
            check(module(type).classification() == dev.riserecode.module.ModuleClassification.BLATANT, type.getSimpleName() + " changes gameplay");
        }
        for (var type : List.of(AimLockModule.class, AutoBowModule.class, FastPlaceModule.class)) {
            check(module(type).classification() == dev.riserecode.module.ModuleClassification.GHOST, type.getSimpleName() + " automates input");
        }
    }

    /** Counts diamond colored pixels in the middle of the view. */
    private static int diamonds(ClientGameTestContext c, String name) {
        c.takeScreenshot("modules-" + name);
        var image = new AtomicReference<NativeImage>();
        c.runOnClient(mc -> Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image::set)); c.waitFor(mc -> image.get() != null, 200);
        try (var value = image.get()) {
            int cyan = 0;
            for (int y = value.getHeight() * 45 / 100; y < value.getHeight() * 70 / 100; y++) { for (int x = value.getWidth() * 40 / 100; x < value.getWidth() * 60 / 100; x++) {
                int color = value.getPixel(x, y), r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
                if (g > r + 40 && b > r + 40 && Math.abs(g - b) < 45 && g > 130) { cyan++; }
            } }
            return cyan;
        }
    }
    private static void xray(ClientGameTestContext c, java.util.function.Consumer<String> server) {
        server.accept("fill -8 -60 6 8 -50 16 minecraft:stone"); server.accept("fill -1 -57 9 1 -55 11 minecraft:diamond_ore"); server.accept("fill -8 -60 5 8 -50 5 minecraft:water");
        c.runOnClient(mc -> { mc.player.setYRot(0); mc.player.setXRot(-20); }); c.waitTicks(60);
        int before = diamonds(c, "xray-off"); check(before < 50, "buried ore is hidden without Xray: " + before);
        var xray = module(XrayModule.class); enable(c, xray, true); c.waitTicks(80);
        int on = diamonds(c, "xray-on"); check(on > 1000, "Xray shows buried ore, lit, through stone and water: " + before + " -> " + on);
        c.runOnClient(mc -> {
            check(Blocks.OAK_STAIRS.defaultBlockState().canOcclude() && Blocks.STONE.defaultBlockState().getRenderShape() == net.minecraft.world.level.block.RenderShape.MODEL, "block data used by the world stays untouched");
            check(XrayModule.filter(Blocks.WATER.defaultBlockState()).isAir() && XrayModule.filter(Blocks.DIAMOND_ORE.defaultBlockState()).is(Blocks.DIAMOND_ORE), "fluids follow the list too");
            set(xray, "Blocks", List.of("minecraft:water"));
        });
        c.waitTicks(5);
        c.runOnClient(mc -> { var stairs = Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true); check(XrayModule.filter(stairs).is(Blocks.WATER), "picked water stays visible inside a hidden waterlogged block"); xray.getSettings().stream().filter(s -> s.getName().equals("Blocks")).forEach(Setting::reset); });
        enable(c, xray, false); c.waitTicks(80);
        int after = diamonds(c, "xray-restored"); check(after < 50, "turning Xray off restores the terrain: " + after);
        server.accept("fill -8 -60 5 8 -50 16 minecraft:air");
    }

    private static void aim(ClientGameTestContext c, java.util.function.Consumer<String> server) {
        var lock = module(AimLockModule.class);
        c.runOnClient(mc -> { mc.player.setYRot(0); mc.player.setXRot(0); set(lock, "Targets", AimLockModule.Targets.MOBS); });
        server.accept("summon husk 3 -60 4 {NoAI:1b,Silent:1b,PersistenceRequired:1b}"); c.waitTicks(20);
        enable(c, lock, true); c.waitTicks(30);
        float locked = c.computeOnClient(mc -> mc.player.getYRot()); check(locked < -25 && locked > -45, "AimLock turns to the mob: " + locked);
        server.accept("kill @e[type=husk]"); c.waitTicks(30);
        float released = c.computeOnClient(mc -> mc.player.getYRot()); check(Math.abs(released - locked) < 2, "the view stays where it is when the target dies: " + locked + " -> " + released);
        enable(c, lock, false); c.waitTicks(3);
        check(Math.abs(c.computeOnClient(mc -> mc.player.getYRot()) - released) < .01, "and when the module is turned off");
        // A restoring owner that takes over from a keeping one returns to the kept view, not an older one.
        c.runOnClient(mc -> {
            var bus = new dev.riserecode.event.EventBus(); var rotations = new dev.riserecode.util.RotationManager(bus, mc);
            mc.player.setYRot(0); mc.player.setXRot(0);
            var keep = rotations.acquire(new Object(), 1, dev.riserecode.util.RotationManager.Release.KEEP); var restore = rotations.acquire(new Object(), 2);
            keep.request(new dev.riserecode.util.RotationManager.Rotation(30, 0), dev.riserecode.util.RotationManager.Mode.SNAPPY, 100); bus.post(new dev.riserecode.event.UpdateEvent(mc, 1));
            restore.request(new dev.riserecode.util.RotationManager.Rotation(90, 0), dev.riserecode.util.RotationManager.Mode.SNAPPY, 100); bus.post(new dev.riserecode.event.UpdateEvent(mc, 2));
            check(mc.player.getYRot() == 90, "the higher priority owner turns the view"); restore.close(); keep.close();
            check(mc.player.getYRot() == 30, "it goes back to the kept view: " + mc.player.getYRot()); rotations.close(); mc.player.setYRot(0);
        });
    }
    private static void bow(ClientGameTestContext c, java.util.function.Consumer<String> server) {
        var bow = module(AutoBowModule.class);
        server.accept("item replace entity @a weapon.mainhand with minecraft:bow"); server.accept("give @a minecraft:arrow 16");
        server.accept("summon husk 4 -60 16 {NoAI:1b,Silent:1b,PersistenceRequired:1b}"); c.waitTicks(10);
        c.runOnClient(mc -> { set(bow, "Aim Assist", true); mc.player.setYRot(0); mc.player.setXRot(0); });
        float health = c.computeOnClient(mc -> mob(mc).getHealth());
        enable(c, bow, true); c.getInput().holdMouse(1);
        boolean hit = false; float yaw = 0;
        for (int i = 0; i < 120 && !hit; i++) {
            c.waitTicks(1); hit = c.computeOnClient(mc -> mob(mc) == null || mob(mc).getHealth() < health); yaw = c.computeOnClient(mc -> mc.player.getYRot());
        }
        String state = c.computeOnClient(mc -> "using=" + mc.player.isUsingItem() + " view=" + mc.player.getYRot() + "/" + mc.player.getXRot() + " mob=" + mob(mc));
        c.getInput().releaseMouse(1); check(hit, "AutoBow aims, shoots at full draw and hits: " + state);
        c.waitTicks(5); float kept = c.computeOnClient(mc -> mc.player.getYRot()); check(Math.abs(yaw) > 5 && Math.abs(kept) > 5, "the aimed view is kept after the shot: " + yaw + " -> " + kept);
        enable(c, bow, false); server.accept("kill @e[type=!player]"); server.accept("clear @a"); c.waitTicks(10);
    }
    private static void melee(ClientGameTestContext c, java.util.function.Consumer<String> server) {
        var reach = module(ReachModule.class); var criticals = module(CriticalsModule.class);
        server.accept("gamemode survival @a");
        server.accept("summon husk 0.5 -60 5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}"); c.waitTicks(10);
        c.runOnClient(mc -> { mc.player.setYRot(0); mc.player.setXRot(0); }); c.waitTicks(3);
        check(c.computeOnClient(mc -> !(mc.hitResult instanceof EntityHitResult)), "a mob 4 blocks away is out of normal reach");
        c.runOnClient(mc -> set(reach, "Reach", 5.0)); enable(c, reach, true); c.waitTicks(3);
        check(c.computeOnClient(mc -> mc.hitResult instanceof EntityHitResult), "Reach targets it");
        enable(c, reach, false); server.accept("tp @e[type=husk] 0.5 -60 2.5"); c.waitTicks(20);
        float plain = damage(c, false), critical; c.waitTicks(20);
        enable(c, criticals, true); critical = damage(c, false);
        check(critical > plain * 1.3, "a ground hit is critical: " + plain + " -> " + critical); check(sent > 0, "the hop was sent");
        c.waitTicks(20); damage(c, true); check(sent == 0, "a sprinting hit cannot be critical, so nothing extra is sent");
        server.accept("kill @e[type=husk]"); server.accept("summon oak_boat 0.5 -60 2.5"); c.waitTicks(30);
        c.runOnClient(mc -> { for (var entity : mc.level.entitiesForRendering()) { if (entity instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat) { hops.clear(); mc.gameMode.attack(mc.player, entity); sent = hops.size(); break; } } });
        check(sent == 0, "a boat takes no critical hits"); enable(c, criticals, false);
        server.accept("kill @e[type=!player]"); server.accept("gamemode creative @a"); c.waitTicks(10);
    }
    private static float damage(ClientGameTestContext c, boolean sprint) {
        float before = c.computeOnClient(mc -> mob(mc).getHealth());
        c.runOnClient(mc -> { mc.player.setSprinting(sprint); hops.clear(); mc.gameMode.attack(mc.player, mob(mc)); sent = hops.size(); }); c.waitTicks(6);
        c.runOnClient(mc -> mc.player.setSprinting(false));
        return before - c.computeOnClient(mc -> mob(mc).getHealth());
    }

    private static void placement(ClientGameTestContext c, java.util.function.Consumer<String> server) {
        var cage = module(CageModule.class);
        server.accept("item replace entity @a weapon.mainhand with minecraft:obsidian 64");
        server.accept("summon husk 0.5 -60 3.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}"); c.waitTicks(10);
        c.runOnClient(mc -> { mc.player.setYRot(0); mc.player.setXRot(0); }); c.waitTicks(3);
        enable(c, cage, true); uses.clear(); c.getInput().pressMouse(1); c.waitTicks(70);
        c.takeScreenshot("modules-cage");
        int placed = c.computeOnClient(mc -> { int count = 0; for (var pos : BlockPos.betweenClosed(-1, -61, 2, 1, -58, 4)) { if (mc.level.getBlockState(pos).is(Blocks.OBSIDIAN)) { count++; } } return count; });
        var perTick = new java.util.HashMap<Integer, Integer>(); uses.forEach(tick -> perTick.merge(tick, 1, Integer::sum));
        check(placed >= 7, "the cage is built: " + placed);
        check(perTick.values().stream().allMatch(count -> count <= 4), "at most the chosen number of placements per tick, plus the player's own click: " + perTick);
        check(uses.size() <= placed * 3, "failed placements are not repeated every tick: " + uses.size() + " packets for " + placed + " blocks");
        enable(c, cage, false); server.accept("kill @e[type=husk]"); server.accept("fill -3 -60 1 3 -56 8 minecraft:air"); server.accept("fill -3 -61 1 3 -61 8 minecraft:grass_block");
        var air = module(AirPlaceModule.class);
        server.accept("item replace entity @a weapon.mainhand with minecraft:stone 64"); c.runOnClient(mc -> { mc.player.setXRot(-60); set(air, "Delay", 5.0); }); c.waitTicks(5);
        enable(c, air, true); uses.clear(); c.getInput().holdMouse(1); c.waitTicks(4); c.getInput().releaseMouse(1); c.waitTicks(4);
        check(c.computeOnClient(mc -> { for (var pos : BlockPos.betweenClosed(-1, -58, 0, 1, -54, 4)) { if (mc.level.getBlockState(pos).is(Blocks.STONE)) { return true; } } return false; }), "AirPlace fills an empty block with no neighbor");
        check(uses.size() == 1, "one placement within the delay: " + uses.size());
        server.accept("fill -3 -59 -3 3 -53 8 minecraft:air"); c.waitTicks(10); uses.clear(); c.getInput().pressMouse(1); c.waitTicks(5); check(uses.size() == 1, "a tap shorter than a tick places one block: " + uses.size());
        c.runOnClient(mc -> { set(air, "Distance", 1.5); mc.player.setXRot(90); }); server.accept("tp @a 0.5 -50 0.5 0 90"); server.accept("fill -3 -51 -3 3 -51 3 minecraft:air");
        enable(c, air, false);
        var fast = module(FastPlaceModule.class); server.accept("fill -3 -60 1 3 -54 12 minecraft:air"); server.accept("tp @a 0.5 -60 0.5 0 40"); c.waitTicks(10);
        uses.clear(); c.getInput().holdMouse(1); c.waitTicks(12); c.getInput().releaseMouse(1); int normal = uses.size(); c.waitTicks(3);
        server.accept("fill -3 -60 -3 3 -54 12 minecraft:air"); c.waitTicks(5);
        enable(c, fast, true); uses.clear(); c.getInput().holdMouse(1); c.waitTicks(12); c.getInput().releaseMouse(1); check(uses.size() > normal, "FastPlace clicks more often: " + normal + " -> " + uses.size()); enable(c, fast, false);
        server.accept("fill -6 -60 -6 6 -54 12 minecraft:air"); server.accept("clear @a"); server.accept("tp @a 0.5 -60 0.5 0 0"); c.waitTicks(10);
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, Double> labels() {
        try { var field = WaypointsModule.class.getDeclaredField("reveal"); field.setAccessible(true); return (Map<UUID, Double>) field.get(module(WaypointsModule.class)); }
        catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static int stored(ClientGameTestContext c) { return c.computeOnClient(mc -> Client.INSTANCE.getMaps().waypoints().all().size()); }
    private static void waypoints(ClientGameTestContext c, java.util.function.Consumer<String> server) {
        c.waitFor(mc -> Client.INSTANCE.getMaps().ready(), 200);
        check(stored(c) == 0, "no waypoints yet");
        c.getInput().pressKey(66); c.waitTicks(4); check(c.computeOnClient(mc -> mc.gui.screen() instanceof WaypointEditScreen), "the add key opens the editor");
        c.getInput().pressKey(256); c.waitTicks(4); check(stored(c) == 0, "Escape stores nothing");
        c.runOnClient(mc -> mc.gui.setScreen(new WaypointManagerScreen(null, Client.INSTANCE.getMaps()))); c.waitTicks(3);
        focus(c, "Add here"); c.getInput().pressKey(257); c.waitTicks(4);
        check(c.computeOnClient(mc -> mc.gui.screen() instanceof WaypointEditScreen), "Enter on Add here opens the editor");
        c.getInput().pressKey(256); c.waitTicks(4); check(stored(c) == 0 && c.computeOnClient(mc -> mc.gui.screen() instanceof WaypointManagerScreen), "cancelling there stores nothing either");
        c.runOnClient(mc -> mc.gui.setScreen(null)); c.waitTicks(2);
        c.getInput().pressKey(66); c.waitTicks(4); c.clickScreenButton("Save"); c.waitTicks(4); check(stored(c) == 1, "Save stores it");
        c.runOnClient(mc -> { var maps = Client.INSTANCE.getMaps(); for (var point : maps.waypoints().all()) { maps.waypoints().remove(point.id()); }
            maps.waypoints().add("Far", 0, -55, 40, maps.dimension()); maps.waypoints().death(1, -56, 45, maps.dimension()); mc.gui.setScreen(null); });
        var overlay = module(WaypointsModule.class); enable(c, overlay, true); c.waitTicks(10);
        check(c.computeOnClient(mc -> labels().size()) == 2, "both points are drawn in the world");
        c.runOnClient(mc -> { var store = Client.INSTANCE.getMaps().waypoints(); store.all().stream().filter(p -> p.death()).forEach(p -> store.put(p.markReached())); }); c.waitTicks(5);
        check(c.computeOnClient(mc -> labels().size()) == 1, "a reached death disappears from the world overlay");
        c.runOnClient(mc -> Client.INSTANCE.getMaps().waypoints().hideReached(false)); c.waitTicks(5); check(c.computeOnClient(mc -> labels().size()) == 2, "and comes back with Show reached");
        enable(c, overlay, false);
        // keyboard only: track and delete a waypoint from the manager
        c.runOnClient(mc -> { var maps = Client.INSTANCE.getMaps(); for (int i = 0; i < 24; i++) { maps.waypoints().add("Point " + i, i, -55, 60 + i, maps.dimension()); } mc.gui.setScreen(new WaypointManagerScreen(null, maps)); }); c.waitTicks(3);
        focus(c, "Point 20, track"); c.getInput().pressKey(257); c.waitTicks(3);
        check(c.computeOnClient(mc -> Client.INSTANCE.getMaps().waypoints().all().stream().anyMatch(p -> p.name().equals("Point 20") && p.tracked())), "Enter tracks a row that was scrolled out of view");
        c.takeScreenshot("modules-manager-keyboard");
        focus(c, "Point 20, delete"); c.getInput().pressKey(257); c.waitTicks(2); c.getInput().pressKey(257); c.waitTicks(2);
        check(c.computeOnClient(mc -> Client.INSTANCE.getMaps().waypoints().all().stream().noneMatch(p -> p.name().equals("Point 20"))), "delete asks once and then deletes");
        // large text on the map screens
        var theme = Client.INSTANCE.getThemeManager();
        for (double size : new double[]{1, 2}) {
            c.runOnClient(mc -> { ((dev.riserecode.setting.DoubleSetting) theme.effective("Font Scale")).setValue(size); mc.gui.setScreen(new WaypointManagerScreen(null, Client.INSTANCE.getMaps())); }); c.waitTicks(10); c.takeScreenshot("modules-manager-font-" + size);
            c.runOnClient(mc -> mc.gui.setScreen(new dev.riserecode.map.WaypointKeysScreen(null))); c.waitTicks(10); c.takeScreenshot("modules-keys-font-" + size);
            c.runOnClient(mc -> mc.gui.setScreen(new WorldMapScreen(null, Client.INSTANCE.getMaps()))); c.waitTicks(20); c.getInput().pressKey(76); c.getInput().setCursorPos(400, 300); c.waitTicks(10); c.takeScreenshot("modules-map-font-" + size);
            c.getInput().pressKey(76); c.getInput().pressMouse(1); c.waitTicks(10); c.takeScreenshot("modules-map-menu-font-" + size); c.getInput().pressKey(256); c.waitTicks(3);
        }
        c.runOnClient(mc -> { ((dev.riserecode.setting.DoubleSetting) theme.effective("Font Scale")).setValue(1.0); mc.gui.setScreen(new WorldMapScreen(null, Client.INSTANCE.getMaps())); }); c.waitTicks(15);
        c.getInput().pressKey(74); c.waitTicks(3); c.getInput().typeChars("abc"); c.getInput().pressKey(257); c.waitTicks(2); int bad = gotoColor(c);
        c.getInput().pressKey(259); c.waitTicks(2); check(bad == 0xFFFF6B6B && gotoColor(c) != bad, "the red error color clears when the text changes");
        c.runOnClient(mc -> mc.gui.setScreen(null)); c.waitTicks(2);
        c.runOnClient(mc -> { var maps = Client.INSTANCE.getMaps(); for (var point : maps.waypoints().all()) { maps.waypoints().remove(point.id()); } });
    }
    private static int gotoColor(ClientGameTestContext c) {
        return c.computeOnClient(mc -> { try { var box = WorldMapScreen.class.getDeclaredField("gotoBox"); box.setAccessible(true); var color = net.minecraft.client.gui.components.EditBox.class.getDeclaredField("textColor"); color.setAccessible(true); return color.getInt(box.get(mc.gui.screen())); } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); } });
    }
    /** Tabs until the control is focused, like a keyboard user would. */
    private static void focus(ClientGameTestContext c, String label) {
        var seen = new ArrayList<String>();
        for (int i = 0; i < 220; i++) {
            c.getInput().pressKey(258); c.waitTicks(1);
            String now = c.computeOnClient(mc -> ((dev.riserecode.ui.component.KeyboardNavigation.ManagedScreen) mc.gui.screen()).riserecode$keyboardNavigation().focusedLabel());
            if (now.startsWith(label)) { return; }
            seen.add(now);
        }
        throw new AssertionError("Tab never reached " + label + ": " + seen.stream().distinct().toList());
    }

    private static void fire(ClientGameTestContext c, java.util.function.Consumer<String> server) {
        server.accept("gamemode survival @a"); server.accept("effect give @a minecraft:fire_resistance 60 0 true"); server.accept("setblock 0 -60 0 minecraft:lava"); c.waitTicks(20);
        c.runOnClient(mc -> { mc.gui.setScreen(null); mc.player.setXRot(-80); }); server.accept("setblock 0 -60 0 minecraft:air"); c.waitTicks(10);
        int normal = flames(c, "fire-normal"); var low = module(LowFireModule.class); c.runOnClient(mc -> set(low, "Height", 0.6)); enable(c, low, true); c.waitTicks(3); int lowered = flames(c, "fire-low");
        check(normal > 1000 && lowered < normal * .8, "LowFire uncovers the view: " + normal + " -> " + lowered + " flame pixels"); enable(c, low, false);
        server.accept("gamemode creative @a");
    }
    private static int flames(ClientGameTestContext c, String name) {
        c.takeScreenshot("modules-" + name); var image = new AtomicReference<NativeImage>();
        c.runOnClient(mc -> Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image::set)); c.waitFor(mc -> image.get() != null, 200);
        try (var value = image.get()) {
            int count = 0;
            for (int y = 0; y < value.getHeight() * 8 / 10; y++) { for (int x = 0; x < value.getWidth(); x++) { int color = value.getPixel(x, y), r = color >> 16 & 255, b = color & 255; if (r > 150 && r > b + 60) { count++; } } }
            return count;
        }
    }
    private static Object field(Object owner, Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(owner); } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static void menus(ClientGameTestContext c) {
        // a waypoint key that waits for input is dropped when the page changes
        var gui = Client.INSTANCE.getClickGui(); var type = dev.riserecode.ui.clickgui.ClickGui.class;
        c.runOnClient(mc -> { gui.open(null); gui.selectPage(dev.riserecode.ui.clickgui.ClickGui.Page.WAYPOINTS); }); c.waitTicks(20);
        var key = dev.riserecode.RiseRecodeClient.waypointKeys().getFirst(); String bound = c.computeOnClient(mc -> key.saveString());
        c.runOnClient(mc -> { var button = ((List<?>) field(gui, type, "actions")).stream().map(dev.riserecode.ui.component.ActionButton.class::cast).filter(b -> b.label().startsWith(net.minecraft.network.chat.Component.translatable(key.getName()).getString())).findFirst().orElseThrow();
            var at = button.getBounds(); button.mouseClicked(at.x() + 2, at.y() + 2, 0); check(field(gui, type, "listeningKey") == key, "the button waits for a key"); gui.selectPage(dev.riserecode.ui.clickgui.ClickGui.Page.SEARCH); });
        c.waitTicks(5); c.getInput().pressKey(75); c.waitTicks(3);
        check(c.computeOnClient(mc -> key.saveString()).equals(bound), "typing on another page does not rebind the waypoint key: " + bound);
        // the cosmetics preview stands still while paused
        c.runOnClient(mc -> { gui.selectPage(dev.riserecode.ui.clickgui.ClickGui.Page.COSMETICS); gui.getCosmeticsEditor().previewPaused(true); }); c.waitTicks(10);
        double still = c.computeOnClient(mc -> gui.getCosmeticsEditor().previewTime()); c.waitTicks(20);
        check(c.computeOnClient(mc -> gui.getCosmeticsEditor().previewTime()) == still, "a paused cosmetics preview does not move");
        c.runOnClient(mc -> gui.getCosmeticsEditor().previewPaused(false)); c.waitTicks(20); check(c.computeOnClient(mc -> gui.getCosmeticsEditor().previewTime()) > still, "and moves again afterwards");
        // block picker: Space selects a focused row, and is a normal character while searching
        var blocks = (dev.riserecode.setting.BlockListSetting) module(XrayModule.class).getSettings().stream().filter(s -> s.getName().equals("Blocks")).findFirst().orElseThrow();
        var picker = dev.riserecode.ui.component.setting.BlockPickerScreen.class;
        c.runOnClient(mc -> mc.gui.setScreen(new dev.riserecode.ui.component.setting.BlockPickerScreen(null, blocks, () -> { }))); c.waitTicks(5);
        c.getInput().typeChars("oak stairs"); c.waitTicks(3); focus(c, "minecraft:oak_stairs");
        c.getInput().pressKey(32); c.getInput().typeChars(" "); c.waitTicks(3);
        check(blocks.getValue().contains("minecraft:oak_stairs") && c.computeOnClient(mc -> field(mc.gui.screen(), picker, "query")).equals("oak stairs"), "Space selects the row and leaves the search alone");
        c.getInput().typeChars("x"); c.waitTicks(1); c.getInput().pressKey(32); c.getInput().typeChars(" "); c.waitTicks(3);
        check(blocks.getValue().contains("minecraft:oak_stairs") && c.computeOnClient(mc -> field(mc.gui.screen(), picker, "query")).equals("oak stairsx "), "typing goes back to the search, so Space no longer changes the row");
        c.runOnClient(mc -> { blocks.reset(); mc.gui.setScreen(null); }); c.waitTicks(3);
    }
    /** The finder's own block pattern, placed at the height it searches, in an ocean and in plains. */
    private static void monument(ClientGameTestContext c, java.util.function.Consumer<String> server) {
        var cracker = module(dev.riserecode.module.modules.SeedCrackerModule.class); enable(c, cracker, true);
        c.runOnClient(mc -> dev.riserecode.seedcracker.finder.ReloadFinders.reloadHeight(mc.level.getMinY(), mc.level.getMaxY()));
        var type = dev.riserecode.seedcracker.finder.structure.MonumentFinder.class; var pieces = new AtomicReference<java.util.Map<?, ?>>();
        c.runOnClient(mc -> { var finder = new dev.riserecode.seedcracker.finder.structure.MonumentFinder(mc.level, new net.minecraft.world.level.ChunkPos(1, 1));
            pieces.set((java.util.Map<?, ?>) field(((List<?>) field(finder, type, "finders")).getFirst(), dev.riserecode.seedcracker.finder.structure.PieceFinder.class, "structure")); });
        pieces.get().forEach((at, block) -> { var pos = ((net.minecraft.core.BlockPos) at).offset(16, 56, 16); server.accept("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(((net.minecraft.world.level.block.state.BlockState) block).getBlock())); });
        c.waitTicks(20); check(c.computeOnClient(NewModulesIntegrationTest::monuments) == 0, "no monument outside an ocean");
        server.accept("fillbiome 0 56 0 47 67 47 minecraft:deep_ocean"); c.waitTicks(20);
        check(c.computeOnClient(NewModulesIntegrationTest::monuments) == 1, "SeedCracker finds an ocean monument"); enable(c, cracker, false);
        server.accept("fillbiome 0 56 0 47 67 47 minecraft:plains"); server.accept("fill 16 56 16 32 62 32 minecraft:air"); c.waitTicks(10);
    }
    private static int monuments(Minecraft mc) { return new dev.riserecode.seedcracker.finder.structure.MonumentFinder(mc.level, new net.minecraft.world.level.ChunkPos(1, 1)).findInChunk().size(); }
}
