package de.flugzeugmod.client.model;

import de.flugzeugmod.client.render.CarRenderState;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.entity.model.EntityModel;

/** Gemeinsames Modell für alle Autos – dreht die Räder und schlägt die Vorderräder ein. */
public class CarModel extends EntityModel<CarRenderState> {
    private static final float MAX_STEER_ANGLE = 0.5f; // ca. 30°

    private final ModelPart frontLeft;
    private final ModelPart frontRight;
    private final ModelPart rearLeft;
    private final ModelPart rearRight;
    private final ModelPart steering;

    public CarModel(ModelPart root) {
        super(root, RenderLayers::entityTranslucent);
        this.frontLeft = root.getChild("wheel_front_left");
        this.frontRight = root.getChild("wheel_front_right");
        this.rearLeft = root.getChild("wheel_rear_left");
        this.rearRight = root.getChild("wheel_rear_right");
        this.steering = root.getChild("steering");
    }

    @Override
    public void setAngles(CarRenderState state) {
        super.setAngles(state);
        frontLeft.pitch = state.wheelAngle;
        frontRight.pitch = state.wheelAngle;
        rearLeft.pitch = state.wheelAngle;
        rearRight.pitch = state.wheelAngle;

        float steer = -state.steer * MAX_STEER_ANGLE;
        frontLeft.yaw = steer;
        frontRight.yaw = steer;
        steering.yaw = steer;
    }
}
