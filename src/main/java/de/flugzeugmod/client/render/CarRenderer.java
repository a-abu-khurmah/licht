package de.flugzeugmod.client.render;

import de.flugzeugmod.client.model.CarModel;
import de.flugzeugmod.entity.CarEntity;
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

public class CarRenderer extends EntityRenderer<CarEntity, CarRenderState> {
    private final CarModel model;
    private final Identifier texture;
    private final float scale;

    public CarRenderer(EntityRendererFactory.Context context, EntityModelLayer layer, Identifier texture, float scale) {
        super(context);
        this.model = new CarModel(context.getPart(layer));
        this.texture = texture;
        this.scale = scale;
        this.shadowRadius = 1.1f * scale;
    }

    @Override
    public CarRenderState createRenderState() {
        return new CarRenderState();
    }

    @Override
    public void updateRenderState(CarEntity car, CarRenderState state, float tickProgress) {
        super.updateRenderState(car, state, tickProgress);
        state.yaw = car.getYaw(tickProgress);
        state.lean = car.getLean(tickProgress);
        state.wheelAngle = car.getWheelAngle(tickProgress);
        state.steer = car.getVisualSteer();
        state.wobble = car.getWobbleTicks() - tickProgress;
        state.wheelie = car.getWheelie(tickProgress);
        state.pivotZ = car.getCarType().pivotZ;
    }

    @Override
    public void render(CarRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
        matrices.push();

        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f - state.yaw));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-state.lean)); // Schräglage in Kurven
        if (Math.abs(state.wheelie) > 0.05f) {
            // Front anheben: um den hinteren Drehpunkt kippen (Motorrad: Hinterrad, Yacht: Heck)
            float rear = state.pivotZ / 16f * scale;
            matrices.translate(0f, 0f, rear);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(state.wheelie));
            matrices.translate(0f, 0f, -rear);
        }
        if (state.wobble > 0f) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(state.wobble) * state.wobble * 0.3f));
        }
        matrices.scale(scale, scale, scale);
        matrices.scale(-1f, -1f, 1f);
        matrices.translate(0f, -1.5f, 0f);

        int overlay = OverlayTexture.getUv(0f, state.wobble > 0f);
        queue.submitModel(model, state, matrices, model.getLayer(texture), state.light, overlay, state.outlineColor, null);

        matrices.pop();
        super.render(state, matrices, queue, cameraState);
    }

    @Override
    protected Box getBoundingBox(CarEntity car) {
        return car.getBoundingBox().expand(2.2 * scale, 0.8 * scale, 2.2 * scale);
    }
}
