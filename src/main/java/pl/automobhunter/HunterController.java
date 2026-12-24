package pl.automobhunter;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public class HunterController {
    private final ModConfig config;
    private boolean running;
    private boolean eating;
    private boolean controlling;
    private String status = "Zatrzymany";

    private LivingEntity target;
    private List<BlockPos> path = new ArrayList<>();
    private int pathIndex;
    private int ticks;
    private int nextPathTick;
    private int nextSearchTick;
    private Vec3 lastProgressPos = Vec3.ZERO;
    private int lastProgressTick;
    private int stuckCount;
    private final Map<Integer, Integer> ignored = new HashMap<>();
    private Vec3 lootPos;
    private int lootUntil;
    private int previousSlot = -1;
    private int kills, stashStep, stashTime;
    private int msgTicks;

    public HunterController(ModConfig config) {
        this.config = config;
    }

    public boolean isRunning() { return running; }

    public String status() { return status; }

    public String targetInfo() {
        if (target == null) return "";
        return String.format("Cel: %s (%.0f/%.0f HP)", target.getType().getDescription().getString(),
                target.getHealth(), target.getMaxHealth());
    }

    public void start() {
        running = true;
        msgTicks = 0;
        status = "Szukanie...";
        ignored.clear();
        nextSearchTick = 0;
    }

    public void stop(String reason) {
        Minecraft mc = Minecraft.getInstance();
        running = false;
        status = reason;
        if (stashStep != 0) mc.options.keyAttack.setDown(false);
        stashStep = 0;
        finishEating(mc);
        releaseKeys(mc);
        clearTarget();
        lootPos = null;
    }

    public void tick(Minecraft mc) {
        if (!running) return;
        ticks++;
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null) {
            stop("Zatrzymany (brak świata)");
            return;
        }
        if (player.isDeadOrDying()) {
            if (config.stopOnDeath) stop("Zatrzymany po śmierci");
            else idle(mc, "Oczekiwanie na odrodzenie");
            return;
        }
        if (config.msgEnabled && !config.msgText.isBlank() && ++msgTicks >= Math.max(30, config.msgEvery) * 20) {
            msgTicks = 0;
            String text = config.msgText.trim();
            if (text.startsWith("/")) player.connection.sendCommand(text.substring(1));
            else player.connection.sendChat(text);
        }
        if (stashStep != 0) {
            stash(mc, player);
            return;
        }
        // inne okna (ekwipunek, czat, skrzynia) wstrzymują bota
        if (mc.screen != null && !(mc.screen instanceof HunterScreen)) {
            idle(mc, "Pauza (otwarte okno)");
            return;
        }
        if (player.isSpectator()) {
            idle(mc, "Niedostępne w trybie obserwatora");
            return;
        }
        if (config.autoEat && mc.screen == null && handleEating(mc, player)) return;
        finishEating(mc);
        if (!config.huntingEnabled) {
            idle(mc, "Polowanie wyłączone w ustawieniach");
            return;
        }

        if (target != null && (!target.isAlive() || target.isRemoved())) {
            if (target.isDeadOrDying()) kills++;
            if (config.pickupItems) {
                lootPos = target.position();
                lootUntil = ticks + 160;
            }
            clearTarget();
            nextSearchTick = 0;
        } else if (target != null && player.distanceTo(target) > config.searchRange + 8) {
            clearTarget();
        }

        if (lootPos != null && collectLoot(mc, player)) return;

        if (config.stashEnabled && kills >= config.stashEvery && mc.screen == null) {
            kills = 0;
            if (hasStashItems(player) && shulkerSlot(player) >= 0) {
                releaseKeys(mc);
                clearTarget();
                next(1);
                return;
            }
        }

        // cel zostaje, aż zginie, ucieknie za daleko albo okaże się nieosiągalny
        if (target == null && ticks >= nextSearchTick) {
            nextSearchTick = ticks + 10;
            target = findNearest(mc, player);
            if (target != null) resetProgress(player);
        }
        if (target == null) {
            idle(mc, config.selectedMobs.isEmpty() ? "Nie zaznaczono potworów" : "Czekam na potwory...");
            return;
        }
        hunt(mc, player);
    }

    private static int shulkerSlot(LocalPlayer player) {
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getItem(i).getItem() instanceof BlockItem item
                    && item.getBlock() instanceof ShulkerBoxBlock) return i;
        }
        return -1;
    }

    private boolean wanted(ItemStack s) {
        return !s.isEmpty() && config.stashItems.contains(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
    }

    private boolean hasStashItems(LocalPlayer player) {
        for (int i = 0; i < 36; i++) if (wanted(player.getInventory().getItem(i))) return true;
        return false;
    }

    private void next(int step) {
        stashStep = step;
        stashTime = ticks;
    }

    // 1 otwórz z ręki (patrząc w niebo), 2 poczekaj na okno, 3 przełóż i zamknij
    private void stash(Minecraft mc, LocalPlayer player) {
        status = "Pakuję do shulkera...";
        int age = ticks - stashTime;
        if (age > 200) {
            stop("Shulker: nie udało się spakować");
            return;
        }
        boolean open = player.containerMenu != player.inventoryMenu;
        if (stashStep == 1) {
            if (age < 10) return;
            int slot = shulkerSlot(player);
            if (slot < 0) {
                stashStep = 0;
                return;
            }
            player.getInventory().setSelectedSlot(slot);
            player.setXRot(-90);
            next(2);
        } else if (stashStep == 2) {
            if (open) next(3);
            // chwila przerwy, żeby serwer dostał nowy obrót głowy
            else if (age % 20 == 5) mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
        } else {
            if (!open) {
                stashStep = 0;
                return;
            }
            if (age < 6 || age % 3 != 0) return;
            var menu = player.containerMenu;
            int top = menu.slots.size() - 36;
            for (int i = top; i < menu.slots.size(); i++) {
                ItemStack item = menu.slots.get(i).getItem();
                boolean fits = menu.slots.subList(0, top).stream().anyMatch(t -> !t.hasItem()
                        || ItemStack.isSameItemSameComponents(t.getItem(), item)
                        && t.getItem().getCount() < item.getMaxStackSize());
                if (wanted(item) && fits) {
                    mc.gameMode.handleInventoryMouseClick(menu.containerId, i, 0, ClickType.QUICK_MOVE, player);
                    return;
                }
            }
            player.closeContainer();
            stashStep = 0;
        }
    }

    private LivingEntity findNearest(Minecraft mc, LocalPlayer player) {
        ignored.values().removeIf(until -> until <= ticks);
        List<LivingEntity> found = new ArrayList<>();
        double range = (double) config.searchRange * config.searchRange;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity living) || !living.isAlive() || ignored.containsKey(e.getId())) continue;
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
            if (player.distanceToSqr(e) <= range && config.selectedMobs.contains(id)) found.add(living);
        }
        found.sort(Comparator.comparingDouble(player::distanceToSqr));
        double reach = player.entityInteractionRange();
        int checked = 0;
        for (LivingEntity mob : found) {
            if (player.hasLineOfSight(mob)
                    && mob.getBoundingBox().distanceToSqr(player.getEyePosition()) <= reach * reach) return mob;
            // najpierw sprawdzamy, czy w ogóle da się dojść (max 3 próby naraz, żeby nie lagowało)
            if (checked++ >= 3) break;
            List<BlockPos> way = findPath(mc, player, startPos(mc, player), mob.position());
            Vec3 end = way.isEmpty() ? player.position() : Vec3.atBottomCenterOf(way.get(way.size() - 1));
            if (mob.getBoundingBox().distanceToSqr(end.add(0, player.getEyeHeight(), 0)) <= reach * reach) return mob;
            ignored.put(mob.getId(), ticks + 600);
        }
        return null;
    }

    private List<BlockPos> findPath(Minecraft mc, LocalPlayer player, BlockPos start, Vec3 goal) {
        return Pathfinder.find(mc.level, start, BlockPos.containing(goal.x, goal.y + 0.2, goal.z),
                config.enterWater || player.isInWater());
    }

    private BlockPos startPos(Minecraft mc, LocalPlayer player) {
        BlockPos start = BlockPos.containing(player.getX(), player.getY() + 0.2, player.getZ());
        // na schodach nogi są "w środku" bloku: drogę liczymy od kratki wyżej
        var feet = mc.level.getBlockState(start).getCollisionShape(mc.level, start);
        if (!feet.isEmpty() && feet.max(net.minecraft.core.Direction.Axis.Y) > 0.5) start = start.above();
        return start;
    }

    private void showPath(Minecraft mc) {
        if (!config.showPath || ticks % 8 != 0) return;
        for (int i = pathIndex; i < path.size(); i++) {
            BlockPos p = path.get(i);
            mc.level.addParticle(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.2, p.getZ() + 0.5, 0, 0, 0);
        }
    }

    private void hunt(Minecraft mc, LocalPlayer player) {
        double dist = Math.sqrt(target.getBoundingBox().distanceToSqr(player.getEyePosition()));
        boolean visible = player.hasLineOfSight(target);
        double reach = player.entityInteractionRange();

        if (visible && dist <= reach) {
            status = "Atak";
            selectWeapon(player);
            lookAt(player, target.getBoundingBox().getCenter(), 40);
            resetProgress(player);
            boolean tooClose = dist > config.attackDistance;
            boolean retreat = target.getType() == EntityType.CREEPER
                    && player.getAttackStrengthScale(0.5f) < 0.9f;
            setKeys(mc, !retreat && tooClose, retreat, player.isInWater());
            if (player.getAttackStrengthScale(0.5f) >= 0.95f) {
                mc.gameMode.attack(player, target);
                player.swing(InteractionHand.MAIN_HAND);
            }
            return;
        }

        status = "Zbliżanie się do celu";
        boolean moving = moveTo(mc, player, target.position());
        // po nowym wyznaczeniu drogi: czy z jej końca da się w ogóle dosięgnąć celu?
        if (!moving || (nextPathTick == ticks + 20 && !canReachFromPathEnd(player, reach))) {
            ignored.put(target.getId(), ticks + 600);
            clearTarget();
            releaseKeys(mc);
        }
    }

    private boolean canReachFromPathEnd(LocalPlayer player, double reach) {
        Vec3 end = path.isEmpty() ? player.position() : Vec3.atBottomCenterOf(path.get(path.size() - 1));
        Vec3 eyes = end.add(0, player.getEyeHeight(), 0);
        return target.getBoundingBox().distanceToSqr(eyes) <= reach * reach;
    }

    private boolean collectLoot(Minecraft mc, LocalPlayer player) {
        ItemEntity item = null;
        double best = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ItemEntity drop && drop.isAlive() && drop.position().distanceToSqr(lootPos) < 36) {
                double d = player.distanceToSqr(drop);
                if (d < best) {
                    best = d;
                    item = drop;
                }
            }
        }
        // przez chwilę po zabiciu czekamy, aż pojawią się przedmioty
        boolean waiting = item == null && lootUntil - ticks > 140;
        if (ticks >= lootUntil || (item == null && !waiting)) {
            lootPos = null;
            path.clear();
            return false;
        }
        status = "Zbieranie przedmiotów";
        if (waiting) {
            releaseKeys(mc);
        } else if (!moveTo(mc, player, item.position())) {
            lootPos = null;
            return false;
        }
        return true;
    }

    /** Zwraca false, gdy nie da się dojść do celu. */
    private boolean moveTo(Minecraft mc, LocalPlayer player, Vec3 goal) {
        BlockPos start = startPos(mc, player);
        if (ticks - lastProgressTick >= 40) {
            if (player.position().distanceToSqr(lastProgressPos) < 0.6) {
                stuckCount++;
                nextPathTick = 0;
                path.clear();
            } else {
                stuckCount = 0;
            }
            lastProgressPos = player.position();
            lastProgressTick = ticks;
            if (stuckCount >= 3) return false;
        }
        if (ticks >= nextPathTick || (pathIndex >= path.size() && ticks >= nextPathTick - 10)) {
            path = findPath(mc, player, start, goal);
            pathIndex = 0;
            nextPathTick = ticks + 20;
        }
        while (pathIndex < path.size()) {
            BlockPos p = path.get(pathIndex);
            double dx = p.getX() + 0.5 - player.getX();
            double dz = p.getZ() + 0.5 - player.getZ();
            if (dx * dx + dz * dz > 0.2 || Math.abs(p.getY() - player.getY()) > 1.2) break;
            pathIndex++;
        }
        showPath(mc);
        Vec3 waypoint;
        if (pathIndex < path.size()) {
            BlockPos p = path.get(pathIndex);
            waypoint = new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
        } else if (player.position().distanceToSqr(goal) < 4) {
            waypoint = goal;
        } else {
            releaseKeys(mc);
            // pusta droga: czekamy na kolejną próbę, a wykrywanie utknięcia przerwie pętlę
            return true;
        }
        float error = lookAt(player, new Vec3(waypoint.x, player.getEyeY(), waypoint.z), 30);
        boolean jump = player.isInWater()
                || (player.onGround() && (waypoint.y - player.getY() > 0.6 || player.horizontalCollision || stuckCount > 0));
        setKeys(mc, error < 45, false, jump);
        return true;
    }

    /** Płynny obrót; zwraca pozostały błąd kąta w poziomie. */
    private float lookAt(LocalPlayer player, Vec3 point, float maxTurn) {
        Vec3 d = point.subtract(player.getEyePosition());
        float yaw = (float) (Mth.atan2(d.z, d.x) * 180 / Math.PI) - 90f;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180 / Math.PI);
        float delta = Mth.wrapDegrees(yaw - player.getYRot());
        player.setYRot(player.getYRot() + Mth.clamp(delta, -maxTurn, maxTurn));
        player.setXRot(Mth.clamp(pitch, -90, 90));
        return Math.max(0, Math.abs(delta) - maxTurn);
    }

    private void selectWeapon(LocalPlayer player) {
        int axe = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(ItemTags.SWORDS)) {
                player.getInventory().setSelectedSlot(i);
                return;
            }
            if (axe < 0 && stack.is(ItemTags.AXES)) axe = i;
        }
        if (axe >= 0) player.getInventory().setSelectedSlot(axe);
    }

    private boolean handleEating(Minecraft mc, LocalPlayer player) {
        if (eating) {
            if (player.isUsingItem()) {
                status = "Jedzenie";
                mc.options.keyUse.setDown(true);
                return true;
            }
            finishEating(mc);
            return false;
        }
        int food = player.getFoodData().getFoodLevel();
        boolean hungry = food <= config.hungerThreshold;
        boolean hurt = player.getHealth() <= config.heartThreshold * 2;
        if (!hungry && !hurt) return false;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.has(DataComponents.FOOD) || isRisky(stack)) continue;
            // przy pełnym głodzie da się zjeść tylko np. złote jabłko
            if (food >= 20 && !stack.get(DataComponents.FOOD).canAlwaysEat()) continue;
            releaseKeys(mc);
            previousSlot = player.getInventory().getSelectedSlot();
            player.getInventory().setSelectedSlot(i);
            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            mc.options.keyUse.setDown(true);
            eating = true;
            status = "Jedzenie";
            return true;
        }
        return false;
    }

    private static boolean isRisky(ItemStack s) {
        return s.is(Items.ROTTEN_FLESH) || s.is(Items.SPIDER_EYE) || s.is(Items.PUFFERFISH)
                || s.is(Items.POISONOUS_POTATO) || s.is(Items.CHICKEN) || s.is(Items.CHORUS_FRUIT)
                || s.is(Items.SUSPICIOUS_STEW) || s.is(Items.GOLDEN_APPLE)
                || s.is(Items.ENCHANTED_GOLDEN_APPLE);
    }

    private void finishEating(Minecraft mc) {
        if (!eating) return;
        eating = false;
        mc.options.keyUse.setDown(false);
        if (mc.player != null && previousSlot >= 0) mc.player.getInventory().setSelectedSlot(previousSlot);
    }

    private void setKeys(Minecraft mc, boolean forward, boolean back, boolean jump) {
        mc.options.keyUp.setDown(forward);
        mc.options.keyDown.setDown(back);
        mc.options.keyJump.setDown(jump);
        controlling = true;
    }

    /** Puszcza tylko klawisze wciśnięte przez bota, nie przeszkadza w ręcznej grze. */
    private void releaseKeys(Minecraft mc) {
        if (controlling) {
            setKeys(mc, false, false, false);
            controlling = false;
        }
    }

    private void idle(Minecraft mc, String reason) {
        status = reason;
        finishEating(mc);
        releaseKeys(mc);
        clearTarget();
    }

    private void clearTarget() {
        target = null;
        path.clear();
        nextPathTick = 0;
    }

    private void resetProgress(LocalPlayer player) {
        lastProgressPos = player.position();
        lastProgressTick = ticks;
        stuckCount = 0;
    }
}
