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
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Ein fahrbares Auto. Gleiches Prinzip wie beim Flugzeug: Der Client des Fahrers
 * berechnet die Bewegung, der Server zieht Treibstoff ab und verteilt Schaden.
 */
public class CarEntity extends Entity implements DrivableVehicle {
    private static final float DEG = MathHelper.RADIANS_PER_DEGREE;
    private static final double GRAVITY = 0.08;

    private static final TrackedData<Float> THROTTLE = DataTracker.registerData(CarEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> FUEL = DataTracker.registerData(CarEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> HEALTH = DataTracker.registerData(CarEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> WOBBLE = DataTracker.registerData(CarEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private final CarType carType;
    private final PositionInterpolator interpolator = new PositionInterpolator(this, 3);

    // ---- Eingaben des Fahrers (setzt der Client jeden Tick) ----
    /** +1 = Gas, -1 = Bremse / Rückwärts. */
    public float inputPedal;
    /** +1 = rechts, -1 = links. */
    public float inputSteer;

    // ---- Fahrzustand ----
    /** Vorzeichenbehaftet: positiv = vorwärts, negativ = rückwärts. */
    private float speed;
    private float steer;
    private float pedal;
    private double verticalVelocity;
    private float fuelAccumulator;
    private int crashCooldown;
    private int hornCooldown;
    private Vec3d lastTickPos;

    // ---- Nur Optik (Client) ----
    private float wheelAngle;
    private float prevWheelAngle;
    private float visualSteer;
    private float lean;
    private float prevLean;
    private float wheelie;
    private float prevWheelie;

    public CarEntity(EntityType<? extends CarEntity> type, World world, CarType carType) {
        super(type, world);
        this.carType = carType;
        this.setNoGravity(true); // Schwerkraft rechnen wir selbst
        this.dataTracker.set(HEALTH, carType.maxHealth);
    }

    // =====================================================================
    //  Daten
    // =====================================================================

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(THROTTLE, 0f);
        builder.add(FUEL, 0);
        builder.add(HEALTH, 30f);
        builder.add(WOBBLE, 0);
    }

    @Override
    protected void readCustomData(ReadView view) {
        setFuel(view.getInt("Fuel", getFuel()));
        setHealth(view.getFloat("Health", carType.maxHealth));
    }

    @Override
    protected void writeCustomData(WriteView view) {
        view.putInt("Fuel", getFuel());
        view.putFloat("Health", getHealth());
    }

    public CarType getCarType() {
        return carType;
    }

    public int getFuel() {
        return dataTracker.get(FUEL);
    }

    public void setFuel(int fuel) {
        dataTracker.set(FUEL, MathHelper.clamp(fuel, 0, carType.maxFuel));
    }

    public float getHealth() {
        return dataTracker.get(HEALTH);
    }

    public void setHealth(float health) {
        dataTracker.set(HEALTH, MathHelper.clamp(health, 0f, carType.maxHealth));
    }

    public float getTrackedThrottle() {
        return dataTracker.get(THROTTLE);
    }

    @Override
    public void setTrackedThrottle(float value) {
        dataTracker.set(THROTTLE, value);
    }

    public int getWobbleTicks() {
        return dataTracker.get(WOBBLE);
    }

    private void setWobbleTicks(int ticks) {
        dataTracker.set(WOBBLE, ticks);
    }

    @Override
    public PositionInterpolator getInterpolator() {
        return interpolator;
    }

    private Vec3d pos() {
        return new Vec3d(getX(), getY(), getZ());
    }

    private Vec3d forward() {
        float yawRad = getYaw() * DEG;
        return new Vec3d(-MathHelper.sin(yawRad), 0, MathHelper.cos(yawRad));
    }

    // =====================================================================
    //  Tick
    // =====================================================================

    @Override
    public void tick() {
        super.tick();
        World world = getEntityWorld();
        if (!world.isClient() && getWobbleTicks() > 0) setWobbleTicks(getWobbleTicks() - 1);
        if (crashCooldown > 0) crashCooldown--;
        if (hornCooldown > 0) hornCooldown--;

        if (isLogicalSideForUpdatingMovement()) {
            interpolator.clear();
            tickDriving();
        } else {
            interpolator.tick();
            setVelocity(Vec3d.ZERO);
            if (lastTickPos != null) {
                // Geschwindigkeit (mit Richtung) aus der Positionsänderung schätzen
                speed = (float) pos().subtract(lastTickPos).dotProduct(forward());
            }
        }
        lastTickPos = pos();

        if (world.isClient()) {
            tickVisuals();
        } else {
            tickServer();
        }
    }

    private static final double BOAT_DRAFT = 0.45; // so tief liegt der Rumpf im Wasser

    /** Physik fürs Boot: Auftrieb, Fahrt nur im Wasser, auf Land festsitzen. */
    private void tickBoat() {
        boolean hasDriver = getControllingPassenger() != null;
        double water = getFluidHeight(FluidTags.WATER);
        boolean floating = water > 0.05;
        boolean engineOn = hasDriver && getFuel() > 0 && floating;
        float in = hasDriver ? inputPedal : 0f;
        float steerIn = hasDriver ? inputSteer : 0f;

        pedal = 0f;
        if (engineOn && in > 0) {
            speed += carType.acceleration * (1f - speed / carType.maxSpeed);
            pedal = 1f;
        } else if (engineOn && in < 0) {
            speed = Math.max(speed - carType.acceleration * (speed > 0 ? 2f : 0.7f), -carType.maxSpeed * 0.25f);
            pedal = 0.4f;
        }
        speed *= floating ? 0.988f : 0.6f;   // Wasserwiderstand bzw. auf Grund gelaufen
        if (Math.abs(speed) < 0.002f) speed = 0f;

        steer += (steerIn - steer) * 0.2f;
        float steerFactor = MathHelper.clamp(Math.abs(speed) / 0.15f, 0.25f, 1f);
        setYaw(getYaw() + steer * carType.turnRate * steerFactor * (speed < 0 ? -1 : 1) * (floating ? 1f : 0f));
        setPitch(0f);

        if (floating) {
            verticalVelocity += (water - BOAT_DRAFT) * 0.06;
            verticalVelocity *= 0.85;
        } else {
            verticalVelocity = Math.max((verticalVelocity - GRAVITY) * 0.98, -2.0);
        }
        Vec3d velocity = forward().multiply(speed).add(0, verticalVelocity, 0);
        setVelocity(velocity);
        move(MovementType.SELF, velocity);

        if (horizontalCollision) {
            if (Math.abs(speed) > 0.4f) triggerCrash(Math.abs(speed) * 0.6f);
            speed *= 0.2f;
        }
        if (verticalCollision && verticalVelocity < 0) verticalVelocity = 0;
        if (!getEntityWorld().isClient()) setTrackedThrottle(pedal);
    }

    private void tickDriving() {
        if (carType.boat) {
            tickBoat();
            return;
        }
        boolean hasDriver = getControllingPassenger() != null;
        boolean engineOn = hasDriver && getFuel() > 0 && !isSubmergedInWater();
        float in = hasDriver ? inputPedal : 0f;
        float steerIn = hasDriver ? inputSteer : 0f;
        boolean ground = isOnGround();

        // --- Gas, Bremse, Rückwärtsgang ---
        pedal = 0f;
        if (engineOn && ground && in > 0) {
            if (speed < -0.01f) {
                speed = Math.min(0f, speed + carType.brake); // erst bremsen, dann vorwärts
            } else {
                speed += carType.acceleration * (1f - speed / carType.maxSpeed);
                pedal = 1f;
            }
        } else if (ground && in < 0) {
            if (speed > 0.01f) {
                speed = Math.max(0f, speed - carType.brake); // Bremse
            } else if (engineOn) {
                speed = Math.max(speed - carType.acceleration * 0.6f, -carType.maxSpeed * 0.35f); // Rückwärts
                pedal = 0.5f;
            }
        } else if (ground) {
            speed *= 0.975f; // Rollwiderstand
        } else {
            speed *= 0.995f; // Luft
        }
        if (isTouchingWater()) speed *= 0.8f;
        if (Math.abs(speed) < 0.003f) speed = 0f;

        // --- Lenken (nur mit Fahrt, rückwärts andersherum) ---
        steer += (steerIn - steer) * 0.35f;
        float grip = ground ? 1f : 0.2f;
        float speedFactor = MathHelper.clamp(Math.abs(speed) / 0.25f, 0f, 1f);
        // Bei hohem Tempo etwas weniger Lenkeinschlag, damit es stabil bleibt
        float highSpeed = 1f - 0.4f * MathHelper.clamp(Math.abs(speed) / carType.maxSpeed, 0f, 1f);
        float yawChange = steer * carType.turnRate * speedFactor * highSpeed * grip * Math.signum(speed);
        setYaw(getYaw() + yawChange);
        setPitch(0f);

        // --- Schwerkraft ---
        if (ground && verticalVelocity <= 0) {
            verticalVelocity = -GRAVITY; // auf den Boden drücken
        } else {
            verticalVelocity = Math.max((verticalVelocity - GRAVITY) * 0.98, -3.0);
        }
        if (isSubmergedInWater()) verticalVelocity = Math.max(verticalVelocity, -0.05);

        Vec3d velocity = forward().multiply(speed).add(0, verticalVelocity, 0);
        setVelocity(velocity);
        move(MovementType.SELF, velocity);

        // --- Aufprall ---
        if (verticalCollision && velocity.y < 0) {
            if (velocity.y < -0.9) triggerCrash((float) (-velocity.y - 0.6));
            verticalVelocity = 0;
        }
        if (horizontalCollision) {
            if (Math.abs(speed) > 0.45f) triggerCrash(Math.abs(speed) * 0.8f);
            speed *= 0.2f;
        }

        if (!getEntityWorld().isClient()) setTrackedThrottle(pedal);
    }

    private void tickServer() {
        boolean hasDriver = getControllingPassenger() != null;
        if (hasDriver && getFuel() > 0) {
            // Leerlauf verbraucht auch ein bisschen
            fuelAccumulator += (0.1f + 0.9f * getTrackedThrottle()) * carType.fuelUse;
            int whole = (int) fuelAccumulator;
            if (whole > 0) {
                setFuel(getFuel() - whole);
                fuelAccumulator -= whole;
            }
        }
    }

    private void tickVisuals() {
        prevWheelAngle = wheelAngle;
        prevLean = lean;
        prevWheelie = wheelie;
        wheelAngle += speed / carType.wheelRadius;

        float yawDelta = MathHelper.wrapDegrees(getYaw() - lastYaw);
        if (Math.abs(speed) > 0.02f) {
            float expected = carType.turnRate * MathHelper.clamp(Math.abs(speed) / 0.25f, 0f, 1f) * Math.signum(speed);
            visualSteer += (MathHelper.clamp(yawDelta / expected, -1f, 1f) - visualSteer) * 0.4f;
        }
        if (carType.boat) {
            // Leichtes Schaukeln auf den Wellen, Bug hebt sich bei Fahrt, Gischt am Heck
            float rel = MathHelper.clamp(Math.abs(speed) / carType.maxSpeed, 0f, 1f);
            lean = MathHelper.sin(age * 0.07f) * 1.6f - yawDelta * rel * 3f;
            wheelie = rel * 5f + MathHelper.sin(age * 0.05f + 1f) * 0.8f;
            if (rel > 0.15f && getFluidHeight(FluidTags.WATER) > 0.05) {
                Vec3d back = forward().multiply(-carType.pivotZ * carType.scale / 16.0);
                Vec3d side = new Vec3d(forward().z, 0, -forward().x).multiply(carType.width * 0.45);
                for (int i = 0; i < 3; i++) {
                    double sgn = random.nextBoolean() ? 1 : -1;
                    getEntityWorld().addParticleClient(ParticleTypes.SPLASH,
                            getX() + back.x + side.x * sgn * random.nextDouble(), getY() + 0.5,
                            getZ() + back.z + side.z * sgn * random.nextDouble(),
                            0, 0.2 * rel, 0);
                }
                getEntityWorld().addParticleClient(ParticleTypes.BUBBLE,
                        getX() + back.x, getY() + 0.2, getZ() + back.z, 0, 0, 0);
            }
        } else if (carType.bike) {
            // Motorrad legt sich IN die Kurve
            float targetLean = yawDelta * Math.abs(speed) * 9f;
            lean += (MathHelper.clamp(targetLean, -30f, 30f) - lean) * 0.25f;
            // Wheelie beim kräftigen Gasgeben aus niedrigem Tempo
            float gas = isLogicalSideForUpdatingMovement() ? pedal : getTrackedThrottle();
            boolean pull = gas > 0.9f && isOnGround() && speed > 0.05f && speed < carType.maxSpeed * 0.55f;
            wheelie += ((pull ? 14f : 0f) - wheelie) * (pull ? 0.12f : 0.25f);
        } else {
            float targetLean = isOnGround() ? -yawDelta * Math.abs(speed) * 2.5f : 0f;
            lean += (MathHelper.clamp(targetLean, -6f, 6f) - lean) * 0.3f;
        }
    }

    // =====================================================================
    //  Schaden
    // =====================================================================

    private void triggerCrash(float impact) {
        if (crashCooldown > 0) return;
        crashCooldown = 20;
        if (getEntityWorld().isClient()) {
            PlaneEntity.clientPacketSender.accept(new CrashPayload(impact));
        } else {
            crash(impact);
        }
    }

    @Override
    public void crash(float impact) {
        if (getEntityWorld().isClient() || isRemoved()) return;
        ServerWorld world = (ServerWorld) getEntityWorld();
        for (Entity passenger : List.copyOf(getPassengerList())) {
            passenger.damage(world, getDamageSources().flyIntoWall(), impact * 10f);
        }
        playSound(ModSounds.CRASH, 1.2f, 1.1f + random.nextFloat() * 0.2f);
        setWobbleTicks(15);
        setHealth(getHealth() - impact * 30f);
        if (getHealth() <= 0f) destroy(world, true);
    }

    @Override
    public void honk() {
        if (hornCooldown > 0 || getEntityWorld().isClient()) return;
        hornCooldown = 12;
        playSound(ModSounds.HORN, carType.boat ? 3f : 1.5f,
                carType == CarType.SPORTS ? 1.15f : carType.bike ? 1.4f : carType.boat ? 0.5f : 0.9f);
    }

    @Override
    public boolean clientDamage(DamageSource source) {
        return true;
    }

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (isAlwaysInvulnerableTo(source)) return false;
        if (isRemoved()) return true;

        Entity attacker = source.getAttacker();
        if (attacker != null && hasPassenger(attacker)) return false;
        emitGameEvent(GameEvent.ENTITY_DAMAGE, attacker);

        // Yacht: man läuft auf ihr herum – nur Schleichen + Schlagen beschädigt sie
        if (carType.boat && attacker instanceof PlayerEntity walker && !walker.isSneaking()) return false;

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
            world.createExplosion(this, getX(), getY() + 0.5, getZ(), 1.5f, World.ExplosionSourceType.NONE);
            dropStack(world, new ItemStack(Items.IRON_INGOT, 3));
            dropStack(world, new ItemStack(ModItems.TIRE, 2));
        } else {
            dropItem(world, ModItems.forCar(carType));
        }
        discard();
    }

    @Override
    public boolean handleFallDamage(double fallDistance, float damagePerDistance, DamageSource damageSource) {
        return false;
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
                if (getFuel() >= carType.maxFuel) {
                    player.sendMessage(Text.translatable("message.flugzeugmod.tank_full").formatted(Formatting.YELLOW), true);
                } else {
                    setFuel(getFuel() + fuelValue);
                    stack.decrementUnlessCreative(1, player);
                    playSound(ModSounds.REFUEL, 1f, 1f);
                    int pct = Math.round(100f * getFuel() / carType.maxFuel);
                    player.sendMessage(Text.translatable("message.flugzeugmod.fuel", pct).formatted(Formatting.GOLD), true);
                }
            }
            return ActionResult.SUCCESS;
        }

        if (stack.isOf(Items.IRON_INGOT) && getHealth() < carType.maxHealth) {
            if (!world.isClient()) {
                setHealth(getHealth() + 10f);
                stack.decrementUnlessCreative(1, player);
                playSound(SoundEvents.BLOCK_ANVIL_USE, 0.6f, 1.3f);
                int pct = Math.round(100f * getHealth() / carType.maxHealth);
                player.sendMessage(Text.translatable("message.flugzeugmod.repaired", pct).formatted(Formatting.GREEN), true);
            }
            return ActionResult.SUCCESS;
        }

        if (player.shouldCancelInteraction()) return ActionResult.PASS;

        if (!world.isClient()) {
            if (player.startRiding(this)) {
                player.sendMessage(Text.translatable("message.flugzeugmod.car_controls"), true);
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
        return getPassengerList().size() < carType.seatCount();
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof PlayerEntity player ? player : null;
    }

    @Override
    protected Vec3d getPassengerAttachmentPos(Entity passenger, EntityDimensions dimensions, float scaleFactor) {
        int index = Math.max(0, getPassengerList().indexOf(passenger));
        return carType.seat(index).rotateY(-getYaw() * DEG);
    }

    @Override
    protected void updatePassengerPosition(Entity passenger, Entity.PositionUpdater positionUpdater) {
        super.updatePassengerPosition(passenger, positionUpdater);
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
        return !carType.boat; // auf der Yacht läuft man über das eigene Deck-System (DeckWalking)
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public float getStepHeight() {
        return carType.stepHeight;
    }

    @Override
    public ItemStack getPickBlockStack() {
        return new ItemStack(ModItems.forCar(carType));
    }

    // =====================================================================
    //  Werte für Tacho, Sound und Renderer
    // =====================================================================

    public float getSpeed() {
        return speed;
    }

    /** Gaspedal dieses Ticks (0..1) – wird an den Server gemeldet. */
    public float getPedal() {
        return pedal;
    }

    public boolean isEngineRunning() {
        return getControllingPassenger() != null && getFuel() > 0;
    }

    public float getWheelAngle(float tickDelta) {
        return MathHelper.lerp(tickDelta, prevWheelAngle, wheelAngle);
    }

    public float getVisualSteer() {
        return visualSteer;
    }

    public float getWheelie(float tickDelta) {
        return MathHelper.lerp(tickDelta, prevWheelie, wheelie);
    }

    public float getLean(float tickDelta) {
        return MathHelper.lerp(tickDelta, prevLean, lean);
    }
}
