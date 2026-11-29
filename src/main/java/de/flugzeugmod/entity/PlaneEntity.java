package de.flugzeugmod.entity;

import de.flugzeugmod.ModSounds;
import de.flugzeugmod.item.ModItems;
import de.flugzeugmod.network.CrashPayload;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.PositionInterpolator;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Das fliegende Flugzeug.
 * <p>
 * Ablauf wie beim Boot: Der Client des Piloten berechnet die Bewegung selbst (flüssige Steuerung),
 * der Server bekommt die Position automatisch über das Vanilla-Fahrzeugpaket.
 * Schub und Aufprall schickt der Client über eigene Pakete, damit der Server
 * Treibstoff abziehen und Schaden verteilen kann.
 */
public class PlaneEntity extends Entity implements DrivableVehicle {
    private static final float DEG = MathHelper.RADIANS_PER_DEGREE;

    private static final TrackedData<Float> THROTTLE = DataTracker.registerData(PlaneEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> FUEL = DataTracker.registerData(PlaneEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> HEALTH = DataTracker.registerData(PlaneEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> WOBBLE = DataTracker.registerData(PlaneEntity.class, TrackedDataHandlerRegistry.INTEGER);

    /** Wird im Client gesetzt, damit diese (gemeinsame) Klasse Pakete senden kann. Auf dem Server passiert nichts. */
    public static Consumer<CustomPayload> clientPacketSender = payload -> {
    };

    private final PlaneType planeType;

    // ---- Eingaben des Piloten (setzt der Client jeden Tick) ----
    /** +1 = Gas geben, -1 = Gas wegnehmen / bremsen. */
    public float inputThrottle;
    /** +1 = rechts, -1 = links. */
    public float inputTurn;
    /** -1 = Nase hoch, +1 = Nase runter. */
    public float inputPitch;

    // ---- Flugzustand ----
    private float throttle;
    private float speed;
    private float fallVelocity;
    private float fuelAccumulator;
    private int crashCooldown;
    private boolean wasLogicalSide;
    private Vec3d lastTickPos;

    // ---- Interpolation für Flugzeuge, die man nicht selbst steuert ----
    private final PositionInterpolator interpolator = new PositionInterpolator(this, 3);

    // ---- Nur Optik (Client) ----
    private float roll;
    private float prevRoll;
    private float propAngle;
    private float prevPropAngle;
    private float propSpeed;
    private float visualTurn;
    private float visualPitch;
    private boolean gearDown = true;

    public PlaneEntity(EntityType<? extends PlaneEntity> type, World world, PlaneType planeType) {
        super(type, world);
        this.planeType = planeType;
        this.setNoGravity(true); // Schwerkraft berechnen wir selbst (verhindert außerdem den "Floating"-Kick)
        this.dataTracker.set(HEALTH, planeType.maxHealth);
    }

    // =====================================================================
    //  Daten
    // =====================================================================

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(THROTTLE, 0f);
        builder.add(FUEL, 0);
        builder.add(HEALTH, 40f);
        builder.add(WOBBLE, 0);
    }

    @Override
    protected void readCustomData(ReadView view) {
        setFuel(view.getInt("Fuel", getFuel()));
        setHealth(view.getFloat("Health", planeType.maxHealth));
    }

    @Override
    protected void writeCustomData(WriteView view) {
        view.putInt("Fuel", getFuel());
        view.putFloat("Health", getHealth());
    }

    public PlaneType getPlaneType() {
        return planeType;
    }

    public int getFuel() {
        return dataTracker.get(FUEL);
    }

    public void setFuel(int fuel) {
        dataTracker.set(FUEL, MathHelper.clamp(fuel, 0, planeType.maxFuel));
    }

    public float getHealth() {
        return dataTracker.get(HEALTH);
    }

    public void setHealth(float health) {
        dataTracker.set(HEALTH, MathHelper.clamp(health, 0f, planeType.maxHealth));
    }

    public float getTrackedThrottle() {
        return dataTracker.get(THROTTLE);
    }

    public void setTrackedThrottle(float value) {
        dataTracker.set(THROTTLE, value);
    }

    public int getWobbleTicks() {
        return dataTracker.get(WOBBLE);
    }

    private void setWobbleTicks(int ticks) {
        dataTracker.set(WOBBLE, ticks);
    }

    // =====================================================================
    //  Tick
    // =====================================================================

    @Override
    public void tick() {
        super.tick();
        if (!getEntityWorld().isClient() && getWobbleTicks() > 0) setWobbleTicks(getWobbleTicks() - 1);
        if (crashCooldown > 0) crashCooldown--;

        tickInterpolation();

        if (isLogicalSideForUpdatingMovement()) {
            tickFlight();
        } else {
            wasLogicalSide = false;
            setVelocity(Vec3d.ZERO);
            // Geschwindigkeit aus der Positionsänderung schätzen (für HUD und falls der Pilot aussteigt)
            if (lastTickPos != null) speed = (float) pos().distanceTo(lastTickPos);
        }
        lastTickPos = pos();

        if (getEntityWorld().isClient()) {
            tickVisuals();
        } else {
            tickServer();
        }
    }

    private void tickInterpolation() {
        if (isLogicalSideForUpdatingMovement()) {
            interpolator.clear();
        } else {
            interpolator.tick();
        }
    }

    /** Seit 1.21.5 übernimmt der PositionInterpolator das weiche Nachführen der Position. */
    @Override
    public PositionInterpolator getInterpolator() {
        return interpolator;
    }

    private Vec3d pos() {
        return new Vec3d(getX(), getY(), getZ());
    }

    /** Die eigentliche Flugphysik (läuft beim Piloten-Client, ohne Pilot auf dem Server). */
    private void tickFlight() {
        if (!wasLogicalSide) {
            throttle = getTrackedThrottle();
            wasLogicalSide = true;
        }

        boolean hasPilot = getControllingPassenger() != null;
        float inThrottle = hasPilot ? inputThrottle : 0f;
        float inTurn = hasPilot ? inputTurn : 0f;
        float inPitch = hasPilot ? inputPitch : 0f;

        // --- Schub ---
        if (inThrottle > 0) throttle = Math.min(1f, throttle + 0.015f);
        else if (inThrottle < 0) throttle = Math.max(0f, throttle - 0.025f);
        if (!hasPilot) throttle = Math.max(0f, throttle - 0.05f);
        if (getFuel() <= 0) throttle = 0f;

        // --- Geschwindigkeit ---
        boolean ground = isOnGround();
        float pitch = getPitch();
        speed += (throttle * planeType.maxSpeed - speed) * planeType.acceleration;
        speed += MathHelper.sin(pitch * DEG) * 0.03f; // Sturzflug beschleunigt, Steigflug bremst
        if (ground) {
            speed *= throttle < 0.05f ? 0.94f : 0.995f;
            if (inThrottle < 0 && throttle <= 0f) speed *= 0.9f; // Bremse
        } else {
            speed *= 0.997f;
        }
        if (isTouchingWater()) speed *= 0.85f;
        speed = MathHelper.clamp(speed, 0f, planeType.maxSpeed * 1.3f);

        float lift = getLift();

        // --- Drehen ---
        float yawRate = ground
                ? planeType.turnRate * MathHelper.clamp(0.3f + speed * 2f, 0f, 1f)
                : planeType.turnRate * (0.4f + 0.6f * lift);
        float yaw = getYaw() + inTurn * yawRate;

        // --- Neigen ---
        if (ground) {
            if (inPitch < 0 && speed >= planeType.takeoffSpeed * 0.85f) {
                pitch += inPitch * planeType.pitchRate; // Abheben
            } else if (pitch < 0) {
                pitch = Math.min(0f, pitch + 2f);
            }
            if (pitch > 0) pitch = Math.max(0f, pitch - 3f);
        } else {
            pitch += inPitch * planeType.pitchRate;
            pitch += (1f - lift) * 1.5f; // Strömungsabriss: Nase sinkt
        }
        pitch = MathHelper.clamp(pitch, -70f, 70f);
        setYaw(yaw);
        setPitch(pitch);

        // --- Bewegung ---
        float yawRad = yaw * DEG;
        float pitchRad = pitch * DEG;
        Vec3d dir = new Vec3d(
                -MathHelper.sin(yawRad) * MathHelper.cos(pitchRad),
                -MathHelper.sin(pitchRad),
                MathHelper.cos(yawRad) * MathHelper.cos(pitchRad));

        if (lift < 1f) {
            fallVelocity = Math.min(fallVelocity + 0.04f * (1f - lift), 1.5f);
        } else {
            fallVelocity *= 0.8f;
        }
        double stick = (ground && pitch >= 0f) ? 0.04 : 0.0; // am Boden bleiben
        Vec3d velocity = dir.multiply(speed).add(0, -fallVelocity - stick, 0);
        if (isSubmergedInWater()) velocity = new Vec3d(velocity.x * 0.5, 0.05, velocity.z * 0.5);

        setVelocity(velocity);
        move(MovementType.SELF, velocity);

        // --- Aufprall ---
        if (verticalCollision && velocity.y < 0) {
            boolean hardLanding = velocity.y < -0.55 || (pitch > 25f && speed > 0.4f);
            if (hardLanding) triggerCrash((float) Math.max(-velocity.y, speed * 0.6f));
            fallVelocity = 0f;
        }
        if (horizontalCollision) {
            if (speed > 0.35f) triggerCrash(speed);
            speed *= 0.3f;
        }

        if (!getEntityWorld().isClient()) setTrackedThrottle(throttle);
    }

    private void tickServer() {
        float t = getTrackedThrottle();
        if (t > 0f && getFuel() > 0) {
            fuelAccumulator += t * planeType.fuelUse;
            int whole = (int) fuelAccumulator;
            if (whole > 0) {
                setFuel(getFuel() - whole);
                fuelAccumulator -= whole;
            }
        }
        if (getFuel() <= 0 && t > 0f) setTrackedThrottle(0f);
    }

    private void tickVisuals() {
        prevRoll = roll;
        prevPropAngle = propAngle;

        float yawDelta = MathHelper.wrapDegrees(getYaw() - lastYaw);
        float pitchDelta = getPitch() - lastPitch;
        float targetRoll = isOnGround() ? 0f : MathHelper.clamp(yawDelta * 10f, -45f, 45f);
        roll += (targetRoll - roll) * 0.2f;
        visualTurn += (MathHelper.clamp(yawDelta / planeType.turnRate, -1f, 1f) - visualTurn) * 0.3f;
        visualPitch += (MathHelper.clamp(pitchDelta / planeType.pitchRate, -1f, 1f) - visualPitch) * 0.3f;

        propSpeed = isEngineRunning() ? 0.35f + getDisplayThrottle() * 1.4f : propSpeed * 0.95f;
        propAngle += propSpeed;

        if (age % 5 == 0) {
            HitResult hit = getEntityWorld().raycast(new RaycastContext(pos(), pos().add(0, -6, 0),
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, this));
            gearDown = hit.getType() != HitResult.Type.MISS;
        }
    }

    // =====================================================================
    //  Schaden
    // =====================================================================

    private void triggerCrash(float impact) {
        if (crashCooldown > 0) return;
        crashCooldown = 20;
        if (getEntityWorld().isClient()) {
            clientPacketSender.accept(new CrashPayload(impact));
        } else {
            crash(impact);
        }
    }

    /** Aufprall – nur auf dem Server. */
    public void crash(float impact) {
        if (getEntityWorld().isClient() || isRemoved()) return;
        float riderDamage = impact * 12f;
        ServerWorld world = (ServerWorld) getEntityWorld();
        for (Entity passenger : List.copyOf(getPassengerList())) {
            passenger.damage(world, getDamageSources().flyIntoWall(), riderDamage);
        }
        playSound(ModSounds.CRASH, 1.5f, 0.9f + random.nextFloat() * 0.2f);
        setWobbleTicks(15);
        setHealth(getHealth() - impact * 30f);
        if (getHealth() <= 0f) destroy(world, true);
    }

    @Override
    public boolean clientDamage(DamageSource source) {
        return true; // Treffer auf dem Client annehmen (Schlag-Animation)
    }

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (isAlwaysInvulnerableTo(source)) return false;
        if (isRemoved()) return true;

        Entity attacker = source.getAttacker();
        if (attacker != null && hasPassenger(attacker)) return false;
        emitGameEvent(GameEvent.ENTITY_DAMAGE, attacker);

        if (attacker instanceof PlayerEntity player && player.isInCreativeMode()) {
            removeAllPassengers();
            discard();
            return true;
        }

        setWobbleTicks(10);
        float dmg = source.isIn(DamageTypeTags.IS_EXPLOSION) ? amount * 2f : amount;
        setHealth(getHealth() - dmg);
        if (getHealth() <= 0f) destroy(world, false);
        return true;
    }

    private void destroy(ServerWorld world, boolean crashed) {
        removeAllPassengers();
        if (crashed) {
            world.createExplosion(this, getX(), getY() + 0.5, getZ(), 2.5f, World.ExplosionSourceType.NONE);
            dropStack(world, new ItemStack(Items.IRON_INGOT, 4));
            dropStack(world, new ItemStack(ModItems.ENGINE));
        } else {
            dropItem(world, ModItems.forPlane(planeType));
        }
        discard();
    }

    @Override
    public boolean handleFallDamage(double fallDistance, float damagePerDistance, DamageSource damageSource) {
        return false; // Landungen behandeln wir selbst
    }

    // =====================================================================
    //  Interaktion
    // =====================================================================

    @Override
    public ActionResult interact(PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        World world = getEntityWorld();

        int fuelValue = ModItems.fuelValue(stack);
        if (fuelValue > 0) {
            if (!world.isClient()) {
                if (getFuel() >= planeType.maxFuel) {
                    player.sendMessage(Text.translatable("message.flugzeugmod.tank_full").formatted(Formatting.YELLOW), true);
                } else {
                    setFuel(getFuel() + fuelValue);
                    stack.decrementUnlessCreative(1, player);
                    playSound(ModSounds.REFUEL, 1f, 1f);
                    int pct = Math.round(100f * getFuel() / planeType.maxFuel);
                    player.sendMessage(Text.translatable("message.flugzeugmod.fuel", pct).formatted(Formatting.GOLD), true);
                }
            }
            return ActionResult.SUCCESS;
        }

        if (stack.isOf(Items.IRON_INGOT) && getHealth() < planeType.maxHealth) {
            if (!world.isClient()) {
                setHealth(getHealth() + 10f);
                stack.decrementUnlessCreative(1, player);
                playSound(SoundEvents.BLOCK_ANVIL_USE, 0.6f, 1.3f);
                int pct = Math.round(100f * getHealth() / planeType.maxHealth);
                player.sendMessage(Text.translatable("message.flugzeugmod.repaired", pct).formatted(Formatting.GREEN), true);
            }
            return ActionResult.SUCCESS;
        }

        if (player.shouldCancelInteraction()) return ActionResult.PASS;

        if (!world.isClient()) {
            if (player.startRiding(this)) {
                player.sendMessage(Text.translatable("message.flugzeugmod.controls"), true);
                return ActionResult.CONSUME;
            }
            return ActionResult.PASS;
        }
        return ActionResult.SUCCESS;
    }

    // =====================================================================
    //  Passagiere
    // =====================================================================

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengerList().size() < planeType.seatCount();
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof PlayerEntity player ? player : null;
    }

    @Override
    protected Vec3d getPassengerAttachmentPos(Entity passenger, EntityDimensions dimensions, float scaleFactor) {
        int index = Math.max(0, getPassengerList().indexOf(passenger));
        return planeType.seat(index)
                .rotateX(-getPitch() * DEG)
                .rotateY(-getYaw() * DEG);
    }

    @Override
    protected void updatePassengerPosition(Entity passenger, Entity.PositionUpdater positionUpdater) {
        super.updatePassengerPosition(passenger, positionUpdater);
        // Blickrichtung dreht beim Kurvenflug mit
        float delta = MathHelper.wrapDegrees(getYaw() - lastYaw);
        if (delta != 0f) {
            passenger.setYaw(passenger.getYaw() + delta);
            passenger.setHeadYaw(passenger.getHeadYaw() + delta);
            if (passenger instanceof LivingEntity living) {
                living.setBodyYaw(living.getBodyYaw() + delta);
            }
        }
    }

    // =====================================================================
    //  Sonstiges
    // =====================================================================

    @Override
    public boolean canHit() {
        return !isRemoved();
    }

    @Override
    public boolean isCollidable(@Nullable Entity entity) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public float getStepHeight() {
        return 1.0f;
    }

    @Override
    public ItemStack getPickBlockStack() {
        return new ItemStack(ModItems.forPlane(planeType));
    }

    // =====================================================================
    //  Werte für HUD, Sound und Renderer
    // =====================================================================

    /** 0 = kein Auftrieb, 1 = voller Auftrieb (fliegt). */
    public float getLift() {
        float t = planeType.takeoffSpeed;
        return MathHelper.clamp((speed - 0.6f * t) / (0.4f * t), 0f, 1f);
    }

    public float getSpeed() {
        return speed;
    }

    public float getDisplayThrottle() {
        return getEntityWorld().isClient() && isLogicalSideForUpdatingMovement() ? throttle : getTrackedThrottle();
    }

    public boolean isEngineRunning() {
        return getControllingPassenger() != null && getFuel() > 0;
    }

    public boolean isStalling() {
        return !isOnGround() && !isTouchingWater() && getLift() < 0.7f;
    }

    public float getRoll(float tickDelta) {
        return MathHelper.lerp(tickDelta, prevRoll, roll);
    }

    public float getPropellerAngle(float tickDelta) {
        return MathHelper.lerp(tickDelta, prevPropAngle, propAngle);
    }

    public float getVisualTurn() {
        return visualTurn;
    }

    public float getVisualPitch() {
        return visualPitch;
    }

    public boolean isGearDown() {
        return gearDown;
    }
}
