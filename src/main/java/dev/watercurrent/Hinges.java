package dev.watercurrent;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.generic.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.rotary.RotaryConstraintConfiguration;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Joints between physics structures, or between a structure and the world. Needs Sable. */
final class Hinges {
    private static final double MAX_DISTANCE = 4;
    /** Space left below a world block, so the swinging part does not catch on it. */
    private static final double WORLD_GAP = 0.5;

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("watercurrent");
    private static final DeferredItem<HingeItem> HINGE =
            ITEMS.register("hinge", () -> new HingeItem(false, new Item.Properties()));
    private static final DeferredItem<HingeItem> BALL_JOINT =
            ITEMS.register("ball_joint", () -> new HingeItem(true, new Item.Properties()));

    private record First(ServerLevel level, BlockPos pos, Direction face) {}
    private record Live(PhysicsConstraintHandle handle, ServerSubLevel a, ServerSubLevel b) {}

    private static final Map<UUID, First> FIRST_CLICK = new HashMap<>();
    private static final Map<HingeData.Hinge, Live> LIVE = new HashMap<>();

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(HINGE.get());
                event.accept(BALL_JOINT.get());
            }
        });
        SableEventPlatform.INSTANCE.onPhysicsTick(Hinges::physicsTick);
    }

    private static ServerSubLevel structureAt(ServerLevel level, BlockPos pos) {
        SubLevel found = Sable.HELPER.getContaining(level, pos);
        return found instanceof ServerSubLevel structure ? structure : null;
    }

    static void click(ServerLevel level, ServerPlayer player, UseOnContext context, boolean ball) {
        BlockPos pos = context.getClickedPos();
        // Sneaking removes a joint only when one is here and no first block is waiting.
        if (player.isShiftKeyDown() && !FIRST_CLICK.containsKey(player.getUUID())
                && remove(level, player, pos)) {
            return;
        }
        First first = FIRST_CLICK.remove(player.getUUID());
        if (first == null || first.level() != level) {
            FIRST_CLICK.put(player.getUUID(), new First(level, pos.immutable(), context.getClickedFace()));
            tell(player, "First block chosen. Now click the other one.");
            return;
        }

        ServerSubLevel a = structureAt(level, first.pos());
        ServerSubLevel b = structureAt(level, pos);
        BlockPos posA = first.pos(), posB = pos.immutable();
        Direction faceA = first.face(), faceB = context.getClickedFace();
        if (a == b) {
            tell(player, a == null ? "At least one block must be physically assembled."
                    : "Both blocks belong to the same structure.");
            return;
        }
        if (a == null) { // keep the world, if involved, on side b
            a = b; b = null;
            BlockPos swapPos = posA; posA = posB; posB = swapPos;
            Direction swapFace = faceA; faceA = faceB; faceB = swapFace;
        }

        Vec3 pointA = faceCentre(posA, faceA);
        Vec3 pointB = faceCentre(posB, faceB);
        if (b == null) pointB = pointB.add(Vec3.atLowerCornerOf(faceB.getNormal()).scale(WORLD_GAP));

        Vec3 worldA = a.logicalPose().transformPosition(pointA);
        Vec3 worldB = b == null ? pointB : b.logicalPose().transformPosition(pointB);
        if (worldA.distanceTo(worldB) > MAX_DISTANCE) {
            tell(player, "Too far apart. Move them within 4 blocks of each other.");
            return;
        }

        // On a wall the hinge turns like a door. On a floor or ceiling it swings the way you look.
        Vec3 normal = Vec3.atLowerCornerOf(faceB.getNormal());
        if (b != null) normal = b.logicalPose().transformNormal(normal);
        Direction look = player.getDirection().getClockWise();
        Vec3 axis = Math.abs(normal.y) < 0.7 ? new Vec3(0, 1, 0) : Vec3.atLowerCornerOf(look.getNormal());

        HingeData data = HingeData.get(level);
        data.hinges.add(new HingeData.Hinge(end(a, posA, pointA, axis), end(b, posB, pointB, axis), ball));
        data.setDirty();
        level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.3f, 1.8f);
        tell(player, ball ? "Ball joint attached." : "Hinge attached.");
    }

    private static HingeData.End end(ServerSubLevel structure, BlockPos block, Vec3 point, Vec3 worldAxis) {
        if (structure == null) return new HingeData.End(null, block, point, worldAxis);
        BlockPos centre = structure.getPlot().getCenterBlock();
        return new HingeData.End(structure.getUniqueId(), block.subtract(centre),
                point.subtract(Vec3.atLowerCornerOf(centre)),
                structure.logicalPose().transformNormalInverse(worldAxis));
    }

    private static Vec3 faceCentre(BlockPos pos, Direction face) {
        return Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5));
    }

    private static boolean remove(ServerLevel level, ServerPlayer player, BlockPos pos) {
        ServerSubLevel structure = structureAt(level, pos);
        HingeData data = HingeData.get(level);
        boolean removed = data.hinges.removeIf(hinge -> {
            boolean match = touches(hinge.a(), structure, pos) || touches(hinge.b(), structure, pos);
            if (match) drop(hinge);
            return match;
        });
        if (removed) {
            data.setDirty();
            tell(player, "Joint removed.");
        }
        return removed;
    }

    private static boolean touches(HingeData.End end, ServerSubLevel structure, BlockPos pos) {
        if (structure == null) return end.structure() == null && end.block().equals(pos);
        return structure.getUniqueId().equals(end.structure());
    }

    private static void drop(HingeData.Hinge hinge) {
        Live live = LIVE.remove(hinge);
        if (live != null && live.handle().isValid()) live.handle().remove();
    }

    private static void tell(ServerPlayer player, String message) {
        player.displayClientMessage(Component.literal(message), true);
    }

    /** Creates joints once both sides are loaded, and drops those whose anchor block is broken. */
    private static void physicsTick(SubLevelPhysicsSystem physics, double timeStep) {
        ServerLevel level = physics.getLevel();
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) return;
        HingeData data = HingeData.get(level);

        boolean changed = data.hinges.removeIf(hinge -> {
            ServerSubLevel a = find(container, hinge.a());
            ServerSubLevel b = find(container, hinge.b());
            if (a == null || (hinge.b().structure() != null && b == null)) {
                drop(hinge); // not loaded right now
                return false;
            }
            if (broken(level, a, hinge.a()) || broken(level, b, hinge.b())) {
                drop(hinge);
                return true;
            }
            Live live = LIVE.get(hinge);
            if (live != null && live.handle().isValid() && live.a() == a && live.b() == b) return false;
            drop(hinge);

            Vector3d pointA = point(a, hinge.a()), pointB = point(b, hinge.b());
            Vector3d axisA = vector(hinge.a().axis()), axisB = vector(hinge.b().axis());
            PhysicsConstraintHandle handle = hinge.ball()
                    ? physics.getPipeline().addConstraint(a, b, new GenericConstraintConfiguration(
                            pointA, pointB, new Quaterniond(), new Quaterniond(),
                            java.util.EnumSet.of(ConstraintJointAxis.LINEAR_X,
                                    ConstraintJointAxis.LINEAR_Y, ConstraintJointAxis.LINEAR_Z)))
                    : physics.getPipeline().addConstraint(a, b,
                            new RotaryConstraintConfiguration(pointA, pointB, axisA, axisB));
            if (handle != null) {
                if (b != null) handle.setContactsEnabled(false);
                LIVE.put(hinge, new Live(handle, a, b));
            }
            return false;
        });
        if (changed) data.setDirty();
    }

    private static ServerSubLevel find(ServerSubLevelContainer container, HingeData.End end) {
        if (end.structure() == null) return null;
        return container.getSubLevel(end.structure()) instanceof ServerSubLevel found && !found.isRemoved()
                ? found : null;
    }

    private static boolean broken(ServerLevel level, ServerSubLevel structure, HingeData.End end) {
        BlockPos pos = structure == null ? end.block() : end.block().offset(structure.getPlot().getCenterBlock());
        return level.isLoaded(pos) && level.getBlockState(pos).isAir();
    }

    private static Vector3d point(ServerSubLevel structure, HingeData.End end) {
        Vector3d point = vector(end.point());
        if (structure != null) point.add(vector(Vec3.atLowerCornerOf(structure.getPlot().getCenterBlock())));
        return point;
    }

    private static Vector3d vector(Vec3 v) {
        return new Vector3d(v.x, v.y, v.z);
    }
}
