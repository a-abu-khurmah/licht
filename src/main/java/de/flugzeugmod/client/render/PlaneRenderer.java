package de.flugzeugmod.client.render;

import de.flugzeugmod.client.model.PlaneModel;
import de.flugzeugmod.entity.PlaneEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public class PlaneRenderer extends EntityRenderer<PlaneEntity, PlaneRenderState> {
    private final PlaneModel model;
    private final Identifier texture;
    private final float scale;
    /** Höhe (in Blöcken), um die das Flugzeug beim Neigen gedreht wird. */
    private final float pivot;

    public PlaneRenderer(EntityRendererFactory.Context context, EntityModelLayer layer, Identifier texture, float scale) {
        super(context);
        this.model = new PlaneModel(context.getPart(layer));
        this.texture = texture;
        this.scale = scale;
        this.pivot = 0.6f * scale;
        this.shadowRadius = 1.3f * scale;
    }

    @Override
    public PlaneRenderState createRenderState() {
        return new PlaneRenderState();
    }

    @Override
    public void updateRenderState(PlaneEntity plane, PlaneRenderState state, float tickProgress) {
        super.updateRenderState(plane, state, tickProgress);
        state.planeType = plane.getPlaneType();
        state.yaw = plane.getYaw(tickProgress);
        state.pitch = plane.getPitch(tickProgress);
        state.roll = plane.getRoll(tickProgress);
        state.propellerAngle = plane.getPropellerAngle(tickProgress);
        state.visualTurn = plane.getVisualTurn();
        state.visualPitch = plane.getVisualPitch();
        state.throttle = plane.getDisplayThrottle();
        state.engineRunning = plane.isEngineRunning();
        state.gearDown = plane.isGearDown();
        state.wobble = plane.getWobbleTicks() - tickProgress;
    }

    @Override
    public void render(PlaneRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
        matrices.push();

        matrices.translate(0f, pivot, 0f);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f - state.yaw));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-state.pitch));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-state.roll));
        if (state.wobble > 0f) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(state.wobble) * state.wobble * 0.4f));
        }

        matrices.scale(scale, scale, scale);
        matrices.scale(-1f, -1f, 1f);
        matrices.translate(0f, pivot / scale - 1.5f, 0f);

        int overlay = OverlayTexture.getUv(0f, state.wobble > 0f);
        queue.submitModel(model, state, matrices, model.getLayer(texture), state.light, overlay, state.outlineColor, null);

        matrices.pop();
        super.render(state, matrices, queue, cameraState);
    }

    /** Das Modell ist viel größer als die Hitbox (Flügel) – sonst verschwindet es am Bildrand. */
    @Override
    protected Box getBoundingBox(PlaneEntity plane) {
        return plane.getBoundingBox().expand(4.0 * scale, 2.0 * scale, 4.0 * scale);
    }
}
