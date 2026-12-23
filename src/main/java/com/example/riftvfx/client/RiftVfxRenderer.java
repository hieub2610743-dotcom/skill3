package com.example.riftvfx.client;

import com.example.riftvfx.RiftVfxMod;
import com.example.riftvfx.entity.RiftVfxEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.RenderUtils;

import java.util.Random;
import java.util.WeakHashMap;

public class RiftVfxRenderer extends GeoEntityRenderer<RiftVfxEntity> {
    private static final Identifier COIN_TEXTURE =
            new Identifier(RiftVfxMod.MOD_ID, "textures/entity/rift_vfx.png");

    // Thong so vet nut (don vi: block)
    private static final float BASE_RIFT_Y = 3.0f;
    private static final float BASE_RIFT_LENGTH = 3.0f;
    private static final float TARGET_RIFT_Y = 15.0f;
    private static final float TARGET_LENGTH = 20.0f;
    private static final float SCALE_LENGTH = TARGET_LENGTH / BASE_RIFT_LENGTH;
    private static final float SCALE_WIDTH = SCALE_LENGTH;

    // Cau hinh buc tuong xu (tuy chinh nhanh tai day)
    private static final float WALL_SPAWN_RATE = 1000.0f; // xu/giay khi khe mo het (tang len 2100 neu muon dac hon nua)
    private static final int MAX_FALLING_COINS = 2800;    // mang rieng cho xu dang roi (khong bi xu duoi dat chiem cho)
    private static final int MAX_GROUND_COINS = 500;      // mang rieng cho xu nay & nam tren dat
    private static final float COIN_SIZE_MIN = 0.30f;     // duong kinh nho nhat (block)
    private static final float COIN_SIZE_MAX = 0.52f;     // duong kinh lon nhat (block)
    private static final float WALL_THICKNESS = 0.05f;    // do day man xu theo phuong vuong goc khe nut (block)
    private static final float TERM_VEL_MIN = 10.0f;      // van toc roi on dinh (block/s) -> giu mat do deu tu dinh toi dat
    private static final float TERM_VEL_MAX = 14.0f;
    private static final float VEL_DRAG = 2.8f;
    private static final float GROUND_GRAVITY = 22.0f;
    private static final float GROUND_CHANCE = 0.38f;
    private static final float GROUND_REST_SEC = 0.45f;
    private static final float GROUND_FADE_SEC = 0.20f;

    // Toa do UV chinh xac cua 4 loai xu trong rift_vfx.png (2048 x 1024)
    private static final float TW = 2048.0f;
    private static final float TH = 1024.0f;
    // [loai]: 0=vang (50%), 1=bac (18%), 2=dong (18%), 3=xanh lam (14%)
    private static final float[] FU0 = {1076f / TW, 1072f / TW, 1264f / TW, 1248f / TW};
    private static final float[] FV0 = {  52f / TH,  240f / TH,   48f / TH,  224f / TH};
    private static final float[] FU1 = {1164f / TW, 1168f / TW, 1360f / TW, 1376f / TW};
    private static final float[] FV1 = { 140f / TH,  332f / TH,  140f / TH,  352f / TH};
    private static final float[] BU0 = {1076f / TW, 1072f / TW, 1264f / TW, 1248f / TW};
    private static final float[] BV0 = { 564f / TH,  752f / TH,  560f / TH,  736f / TH};
    private static final float[] BU1 = {1164f / TW, 1168f / TW, 1360f / TW, 1376f / TW};
    private static final float[] BV1 = { 652f / TH,  844f / TH,  652f / TH,  864f / TH};

    // Trong so mo rong tu seg_01..seg_16 de tuong xu day deu suot chieu dai khe nut (bo 2 dau mut trong seg_01 & seg_16)
    private static final int SEG_COUNT = 16;
    private static final float[] SEG_WEIGHT = {
            0.0f, 2.2f, 2.48f, 2.81f, 4.36f, 3.33f, 4.31f, 4.45f,
            4.55f, 4.27f, 4.31f, 3.61f, 3.19f, 2.2f, 2.2f, 0.0f
    };

    private static final float PI_HALF = (float) (Math.PI * 0.5);

    private final WeakHashMap<RiftVfxEntity, CoinWallState> wallStates = new WeakHashMap<>();
    private final Matrix4f currentBaseInverse = new Matrix4f();
    private final Vector4f tmpVec = new Vector4f();
    private CoinWallState currentWallState = null;

    public RiftVfxRenderer(EntityRendererFactory.Context renderManager) {
        super(renderManager, new RiftVfxModel());
        this.shadowRadius = 0.0f;
    }

    @Override
    public RenderLayer getRenderType(RiftVfxEntity animatable, Identifier texture,
                                     @Nullable VertexConsumerProvider bufferSource, float partialTick) {
        return RenderLayer.getEntityTranslucentEmissive(texture);
    }

    @Override
    public void render(RiftVfxEntity entity, float entityYaw, float partialTick,
                       MatrixStack poseStack, VertexConsumerProvider bufferSource, int packedLight) {
        CoinWallState state = this.wallStates.computeIfAbsent(entity, e -> new CoinWallState(e.getId()));

        poseStack.push();
        poseStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-entityYaw));

        // Luu nghich dao ma tran goc de quy doi chinh xac toa do tung manh rift_seg_XX ve he toa do buc tuong
        this.currentBaseInverse.set(poseStack.peek().getPositionMatrix()).invert();
        this.currentWallState = state;
        for (int i = 0; i < SEG_COUNT; i++) {
            state.segOpen[i] = false;
        }

        super.render(entity, 0.0f, partialTick, poseStack, bufferSource, LightmapTextureManager.MAX_LIGHT_COORDINATE);
        this.currentWallState = null;

        // Cap nhat & ve buc tuong xu ngay trong cung he toa do voi vet nut
        float openSec = (entity.age + partialTick) / 20.0f;
        float groundY = entity.getGroundOffsetY();
        updateCoinWall(state, openSec, groundY);
        renderCoinWall(state, poseStack, bufferSource);

        poseStack.pop();
    }

    @Override
    public void renderRecursively(
            MatrixStack poseStack,
            RiftVfxEntity animatable,
            GeoBone bone,
            RenderLayer renderType,
            VertexConsumerProvider bufferSource,
            VertexConsumer buffer,
            boolean isReRender,
            float partialTick,
            int packedLight,
            int packedOverlay,
            float red, float green, float blue, float alpha
    ) {
        String name = bone.getName();

        // Bo 44 dong xu cu cua GeckoLib de dung tron bo he thong buc tuong xu
        if (name.equals("coins") || name.startsWith("coin_")) {
            return;
        }

        // Vet nut (rift_body): nang len cao 25 block, dai 20 block
        if (name.equals("rift_body")) {
            poseStack.push();
            poseStack.translate(0.0f, TARGET_RIFT_Y - BASE_RIFT_Y, 0.0f);
            RenderUtils.translateMatrixToBone(poseStack, bone);
            RenderUtils.translateToPivotPoint(poseStack, bone);
            RenderUtils.rotateMatrixAroundBone(poseStack, bone);
            RenderUtils.scaleMatrixForBone(poseStack, bone);
            poseStack.scale(SCALE_WIDTH, SCALE_LENGTH, 1.0f);
            RenderUtils.translateAwayFromPivotPoint(poseStack, bone);

            if (!bone.isHidden()) {
                this.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            }
            this.renderChildBones(poseStack, animatable, bone, renderType, bufferSource, buffer,
                    isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
            poseStack.pop();
            return;
        }

        // Ghi lai vi tri & trang thai mo/dong cua tung manh rift_seg_01..16
        if (name.length() == 11 && name.startsWith("rift_seg_") && this.currentWallState != null) {
            int segIdx = parseSegIndex(name);
            if (segIdx >= 0 && segIdx < SEG_COUNT) {
                boolean isOpen = !bone.isHidden() && bone.getScaleX() > 0.20f && bone.getScaleY() > 0.20f;
                this.currentWallState.segOpen[segIdx] = isOpen;
                if (isOpen) {
                    poseStack.push();
                    RenderUtils.translateMatrixToBone(poseStack, bone);
                    RenderUtils.translateToPivotPoint(poseStack, bone);
                    RenderUtils.rotateMatrixAroundBone(poseStack, bone);
                    RenderUtils.scaleMatrixForBone(poseStack, bone);
                   // Dòng mới (lật ngược lại đúng tâm pixel rãnh nứt: +pivotX - 2*pivotX = -pivotX):
                    this.tmpVec.set(-2.0f * bone.getPivotX() / 16.0f, -1.5f / 16.0f, 0.0f, 1.0f);
                    poseStack.peek().getPositionMatrix().transform(this.tmpVec);
                    this.currentBaseInverse.transform(this.tmpVec);
                    this.currentWallState.segX[segIdx] = this.tmpVec.x();
                    this.currentWallState.segY[segIdx] = this.tmpVec.y();
                    this.currentWallState.segZ[segIdx] = this.tmpVec.z();
                    this.currentWallState.segValid[segIdx] = true;
                    poseStack.pop();
                }
            }
        }

        // Tia lua (giu vi tri doc theo khe nut 20 block, khu meo cube)
        if (name.startsWith("spark_")) {
            poseStack.push();
            RenderUtils.translateMatrixToBone(poseStack, bone);
            RenderUtils.translateToPivotPoint(poseStack, bone);
            poseStack.scale(1.0f / SCALE_WIDTH, 1.0f / SCALE_LENGTH, 1.0f);
            RenderUtils.rotateMatrixAroundBone(poseStack, bone);
            RenderUtils.scaleMatrixForBone(poseStack, bone);
            RenderUtils.translateAwayFromPivotPoint(poseStack, bone);

            if (!bone.isHidden()) {
                this.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            }
            poseStack.pop();
            return;
        }

        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    private static int parseSegIndex(String name) {
        int tens = name.charAt(9) - '0';
        int ones = name.charAt(10) - '0';
        if (tens < 0 || tens > 9 || ones < 0 || ones > 9) {
            return -1;
        }
        return tens * 10 + ones - 1;
    }

    private static void updateCoinWall(CoinWallState s, float openSec, float groundY) {
        if (s.lastOpenSec < 0.0f) {
            s.lastOpenSec = openSec;
            // Neu vao game luc vet nut da mo san thi mo phong nhanh cho day buc tuong
            int warmSteps = Math.min(36, (int) (openSec / 0.05f));
            for (int w = 0; w < warmSteps; w++) {
                stepCoinWall(s, 0.05f, groundY);
            }
            return;
        }
        float dt = openSec - s.lastOpenSec;
        s.lastOpenSec = openSec;
        if (dt <= 0.0f) {
            return;
        }
        if (dt > 0.1f) {
            dt = 0.1f;
        }
        // Chia buoc nho neu FPS thap de khong bi dut quang
        while (dt > 0.0f) {
            float sub = Math.min(dt, 0.033f);
            stepCoinWall(s, sub, groundY);
            dt -= sub;
        }
    }

    private static void stepCoinWall(CoinWallState s, float dt, float groundY) {
        // Tinh vector tiep tuyen (ux, uz) & phap tuyen (nx, nz) tu chinh cac manh khe nut dang hien thi
        int firstValid = -1;
        int lastValid = -1;
        float totalWeight = 0.0f;
        for (int i = 1; i < SEG_COUNT - 1; i++) {
            if (s.segValid[i]) {
                if (firstValid < 0) firstValid = i;
                lastValid = i;
            }
            if (s.segOpen[i] && s.segValid[i]) {
                totalWeight += SEG_WEIGHT[i];
            }
        }
        float ux = 0.0f, uz = 1.0f;
        if (firstValid >= 0 && lastValid > firstValid) {
            float dx = s.segX[lastValid] - s.segX[firstValid];
            float dz = s.segZ[lastValid] - s.segZ[firstValid];
            float len = (float) Math.hypot(dx, dz);
            if (len > 0.1f) {
                ux = dx / len;
                uz = dz / len;
            }
        }
        float nx = -uz;
        float nz = ux;

        // 1. Spawn xu moi lien tuc doc theo toan bo doan dang mo
        if (totalWeight > 0.0f) {
            float fullWeight = 0.0f;
            for (int i = 1; i < SEG_COUNT - 1; i++) fullWeight += SEG_WEIGHT[i];
            float rate = WALL_SPAWN_RATE * (totalWeight / fullWeight);
            s.spawnAcc += rate * dt;
            int toSpawn = (int) s.spawnAcc;
            s.spawnAcc -= toSpawn;
            for (int k = 0; k < toSpawn; k++) {
                if (s.fCount >= MAX_FALLING_COINS) {
                    break;
                }
                spawnFallingCoin(s, totalWeight, nx, nz, ux, uz);
            }
        }

        // 2. Cap nhat xu dang roi (mang rieng -> khong bao gio bi tac)
        int i = 0;
        while (i < s.fCount) {
            float vy = s.fVy[i] + (-s.fVterm[i] - s.fVy[i]) * Math.min(1.0f, VEL_DRAG * dt);
            float x = s.fX[i] + s.fVx[i] * dt;
            float y = s.fY[i] + vy * dt;
            float z = s.fZ[i] + s.fVz[i] * dt;
            float size = s.fSize[i];
            s.fRx[i] += s.fWrx[i] * dt;
            s.fRy[i] += s.fWry[i] * dt;
            s.fRz[i] += s.fWrz[i] * dt;

            if (y <= groundY + 0.5f * size) {
                if (s.rng.nextFloat() < GROUND_CHANCE) {
                    pushGroundCoin(s, x, groundY + 0.5f * size, z,
                            s.fVx[i] * 1.5f + nx * randRange(s.rng, -2.2f, 2.2f) + ux * randRange(s.rng, -0.8f, 0.8f),
                            Math.abs(vy) * randRange(s.rng, 0.16f, 0.30f),
                            s.fVz[i] * 1.5f + nz * randRange(s.rng, -2.2f, 2.2f) + uz * randRange(s.rng, -0.8f, 0.8f),
                            size, s.fRx[i], s.fRy[i], s.fRz[i], s.fType[i]);
                }
                s.removeFalling(i);
            } else {
                s.fX[i] = x;
                s.fY[i] = y;
                s.fZ[i] = z;
                s.fVy[i] = vy;
                i++;
            }
        }

        // 3. Cap nhat xu nay & nam tren mat dat
        int j = 0;
        while (j < s.gCount) {
            if (s.gState[j] == 0) {
                float vy = s.gVy[j] - GROUND_GRAVITY * dt;
                float x = s.gX[j] + s.gVx[j] * dt;
                float y = s.gY[j] + vy * dt;
                float z = s.gZ[j] + s.gVz[j] * dt;
                s.gRx[j] += 7.5f * dt;
                s.gRy[j] += 4.5f * dt;
                if (y <= groundY + 0.04f) {
                    s.gY[j] = groundY + 0.04f;
                    s.gX[j] = x;
                    s.gZ[j] = z;
                    s.gRx[j] = PI_HALF; // nam phang sat mat dat
                    s.gState[j] = 1;
                    s.gTimer[j] = 0.0f;
                } else {
                    s.gX[j] = x;
                    s.gY[j] = y;
                    s.gZ[j] = z;
                    s.gVy[j] = vy;
                }
                j++;
            } else {
                s.gTimer[j] += dt;
                if (s.gTimer[j] >= GROUND_REST_SEC + GROUND_FADE_SEC) {
                    s.removeGround(j);
                } else {
                    j++;
                }
            }
        }
    }

    private static void spawnFallingCoin(CoinWallState s, float totalWeight, float nx, float nz, float ux, float uz) {
        float pick = s.rng.nextFloat() * totalWeight;
        int chosen = 1;
        for (int i = 1; i < SEG_COUNT - 1; i++) {
            if (s.segOpen[i] && s.segValid[i]) {
                pick -= SEG_WEIGHT[i];
                if (pick <= 0.0f) {
                    chosen = i;
                    break;
                }
            }
        }
        // Noi suy giua 2 segment ke nhau dang mo de xoa sach vach soc theo dot
        float frac = randRange(s.rng, -0.5f, 0.5f);
        int neighbor = Math.max(1, Math.min(SEG_COUNT - 2, chosen + (frac >= 0.0f ? 1 : -1)));
        float bx, by, bz;
        if (s.segValid[neighbor] && s.segOpen[neighbor]) {
            float t = Math.abs(frac);
            bx = s.segX[chosen] * (1.0f - t) + s.segX[neighbor] * t;
            by = s.segY[chosen] * (1.0f - t) + s.segY[neighbor] * t;
            bz = s.segZ[chosen] * (1.0f - t) + s.segZ[neighbor] * t;
        } else {
            bx = s.segX[chosen];
            by = s.segY[chosen];
            bz = s.segZ[chosen];
        }

        float offPerp = randRange(s.rng, -WALL_THICKNESS, WALL_THICKNESS);
        float offAlong = randRange(s.rng, -0.25f, 0.25f);
        float rType = s.rng.nextFloat();
        byte type = (rType < 0.50f) ? (byte) 0 : (rType < 0.68f) ? (byte) 1 : (rType < 0.86f) ? (byte) 2 : (byte) 3;

        int idx = s.fCount++;
        s.fX[idx] = bx + nx * offPerp + ux * offAlong;
        s.fY[idx] = by - 0.12f + randRange(s.rng, -0.10f, 0.10f);
        s.fZ[idx] = bz + nz * offPerp + uz * offAlong;
        s.fVx[idx] = nx * randRange(s.rng, -0.60f, 0.60f) + ux * randRange(s.rng, -0.25f, 0.25f);
        s.fVy[idx] = randRange(s.rng, -7.0f, -3.5f);
        s.fVz[idx] = nz * randRange(s.rng, -0.60f, 0.60f) + uz * randRange(s.rng, -0.25f, 0.25f);
        s.fVterm[idx] = randRange(s.rng, TERM_VEL_MIN, TERM_VEL_MAX);
        s.fSize[idx] = randRange(s.rng, COIN_SIZE_MIN, COIN_SIZE_MAX);
        s.fRx[idx] = randRange(s.rng, -1.1f, 1.1f);
        s.fRy[idx] = randRange(s.rng, 0.0f, 6.283185f);
        s.fRz[idx] = randRange(s.rng, 0.0f, 6.283185f);
        s.fWrx[idx] = randRange(s.rng, -8.5f, 8.5f);
        s.fWry[idx] = randRange(s.rng, -7.5f, 7.5f);
        s.fWrz[idx] = randRange(s.rng, -5.0f, 5.0f);
        s.fType[idx] = type;
    }

    private static void pushGroundCoin(CoinWallState s, float x, float y, float z,
                                       float vx, float vy, float vz, float size,
                                       float rx, float ry, float rz, byte type) {
        int idx;
        if (s.gCount < MAX_GROUND_COINS) {
            idx = s.gCount++;
        } else {
            idx = s.gOverwrite;
            s.gOverwrite = (s.gOverwrite + 1) % MAX_GROUND_COINS;
        }
        s.gX[idx] = x;
        s.gY[idx] = y;
        s.gZ[idx] = z;
        s.gVx[idx] = vx;
        s.gVy[idx] = vy;
        s.gVz[idx] = vz;
        s.gSize[idx] = size;
        s.gRx[idx] = rx;
        s.gRy[idx] = ry;
        s.gRz[idx] = rz;
        s.gState[idx] = 0;
        s.gTimer[idx] = 0.0f;
        s.gType[idx] = type;
    }

    private static void renderCoinWall(CoinWallState s, MatrixStack poseStack, VertexConsumerProvider bufferSource) {
        if (s.fCount == 0 && s.gCount == 0) {
            return;
        }
        VertexConsumer vc = bufferSource.getBuffer(RenderLayer.getEntityCutout(COIN_TEXTURE));
        MatrixStack.Entry entry = poseStack.peek();
        Matrix4f posMat = entry.getPositionMatrix();
        Matrix3f nrmMat = entry.getNormalMatrix();

        for (int i = 0; i < s.fCount; i++) {
            emitCoin(vc, posMat, nrmMat,
                    s.fX[i], s.fY[i], s.fZ[i],
                    s.fSize[i], s.fRx[i], s.fRy[i], s.fRz[i], s.fType[i]);
        }
        for (int j = 0; j < s.gCount; j++) {
            float sz = s.gSize[j];
            if (s.gState[j] == 1 && s.gTimer[j] > GROUND_REST_SEC) {
                float fade = 1.0f - (s.gTimer[j] - GROUND_REST_SEC) / GROUND_FADE_SEC;
                if (fade <= 0.01f) continue;
                sz *= fade;
            }
            emitCoin(vc, posMat, nrmMat,
                    s.gX[j], s.gY[j], s.gZ[j],
                    sz, s.gRx[j], s.gRy[j], s.gRz[j], s.gType[j]);
        }
    }

    private static void emitCoin(
            VertexConsumer vc, Matrix4f posMat, Matrix3f nrmMat,
            float px, float py, float pz, float diameter,
            float rx, float ry, float rz, byte type
    ) {
        float r = diameter * 0.5f;
        float ht = diameter * 0.03f;

        float cx = (float) Math.cos(rx), sx = (float) Math.sin(rx);
        float cy = (float) Math.cos(ry), sy = (float) Math.sin(ry);
        float cz = (float) Math.cos(rz), sz = (float) Math.sin(rz);

        // Truc X, Y sau phep quay Ry * Rx
        float xx = cy,        xy = 0.0f, xz = -sy;
        float yx = sx * sy,   yy = cx,   yz = sx * cy;
        float nx = cx * sy,   ny = -sx,  nz = cx * cy;

        // Xoay them goc rz quanh phap tuyen N
        float cxx = xx * cz + yx * sz;
        float cxy = xy * cz + yy * sz;
        float cxz = xz * cz + yz * sz;
        float cyx = -xx * sz + yx * cz;
        float cyy = -xy * sz + yy * cz;
        float cyz = -xz * sz + yz * cz;

        float rxx = cxx * r, rxy = cxy * r, rxz = cxz * r;
        float ryx = cyx * r, ryy = cyy * r, ryz = cyz * r;
        float hnx = nx * ht, hny = ny * ht, hnz = nz * ht;

        float fu0 = FU0[type], fv0 = FV0[type], fu1 = FU1[type], fv1 = FV1[type];
        float bu0 = BU0[type], bv0 = BV0[type], bu1 = BU1[type], bv1 = BV1[type];

        // Mat truoc (+N, CCW)
        float fx = px + hnx, fy = py + hny, fz = pz + hnz;
        vc.vertex(posMat, fx - rxx - ryx, fy - rxy - ryy, fz - rxz - ryz).color(255, 255, 255, 255).texture(fu0, fv1).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(nrmMat, nx, ny, nz).next();
        vc.vertex(posMat, fx + rxx - ryx, fy + rxy - ryy, fz + rxz - ryz).color(255, 255, 255, 255).texture(fu1, fv1).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(nrmMat, nx, ny, nz).next();
        vc.vertex(posMat, fx + rxx + ryx, fy + rxy + ryy, fz + rxz + ryz).color(255, 255, 255, 255).texture(fu1, fv0).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(nrmMat, nx, ny, nz).next();
        vc.vertex(posMat, fx - rxx + ryx, fy - rxy + ryy, fz - rxz + ryz).color(255, 255, 255, 255).texture(fu0, fv0).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(nrmMat, nx, ny, nz).next();

        // Mat sau (-N, CCW)
        float bx = px - hnx, by = py - hny, bz = pz - hnz;
        vc.vertex(posMat, bx + rxx - ryx, by + rxy - ryy, bz + rxz - ryz).color(255, 255, 255, 255).texture(bu0, bv1).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(nrmMat, -nx, -ny, -nz).next();
        vc.vertex(posMat, bx - rxx - ryx, by - rxy - ryy, bz - rxz - ryz).color(255, 255, 255, 255).texture(bu1, bv1).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(nrmMat, -nx, -ny, -nz).next();
        vc.vertex(posMat, bx - rxx + ryx, by - rxy + ryy, bz - rxz + ryz).color(255, 255, 255, 255).texture(bu1, bv0).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(nrmMat, -nx, -ny, -nz).next();
        vc.vertex(posMat, bx + rxx + ryx, by + rxy + ryy, bz + rxz + ryz).color(255, 255, 255, 255).texture(bu0, bv0).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(nrmMat, -nx, -ny, -nz).next();
    }

    private static float randRange(Random rng, float min, float max) {
        return min + rng.nextFloat() * (max - min);
    }

    private static final class CoinWallState {
        final Random rng;
        float lastOpenSec = -1.0f;
        float spawnAcc = 0.0f;

        final float[] segX = new float[SEG_COUNT];
        final float[] segY = new float[SEG_COUNT];
        final float[] segZ = new float[SEG_COUNT];
        final boolean[] segOpen = new boolean[SEG_COUNT];
        final boolean[] segValid = new boolean[SEG_COUNT];

        // Mang xu dang roi
        int fCount = 0;
        final float[] fX = new float[MAX_FALLING_COINS];
        final float[] fY = new float[MAX_FALLING_COINS];
        final float[] fZ = new float[MAX_FALLING_COINS];
        final float[] fVx = new float[MAX_FALLING_COINS];
        final float[] fVy = new float[MAX_FALLING_COINS];
        final float[] fVz = new float[MAX_FALLING_COINS];
        final float[] fVterm = new float[MAX_FALLING_COINS];
        final float[] fSize = new float[MAX_FALLING_COINS];
        final float[] fRx = new float[MAX_FALLING_COINS];
        final float[] fRy = new float[MAX_FALLING_COINS];
        final float[] fRz = new float[MAX_FALLING_COINS];
        final float[] fWrx = new float[MAX_FALLING_COINS];
        final float[] fWry = new float[MAX_FALLING_COINS];
        final float[] fWrz = new float[MAX_FALLING_COINS];
        final byte[] fType = new byte[MAX_FALLING_COINS];

        // Mang xu cham dat
        int gCount = 0;
        int gOverwrite = 0;
        final float[] gX = new float[MAX_GROUND_COINS];
        final float[] gY = new float[MAX_GROUND_COINS];
        final float[] gZ = new float[MAX_GROUND_COINS];
        final float[] gVx = new float[MAX_GROUND_COINS];
        final float[] gVy = new float[MAX_GROUND_COINS];
        final float[] gVz = new float[MAX_GROUND_COINS];
        final float[] gSize = new float[MAX_GROUND_COINS];
        final float[] gRx = new float[MAX_GROUND_COINS];
        final float[] gRy = new float[MAX_GROUND_COINS];
        final float[] gRz = new float[MAX_GROUND_COINS];
        final byte[] gState = new byte[MAX_GROUND_COINS];
        final float[] gTimer = new float[MAX_GROUND_COINS];
        final byte[] gType = new byte[MAX_GROUND_COINS];

        CoinWallState(int seed) {
            this.rng = new Random(seed * 31L + 1337L);
        }

        void removeFalling(int idx) {
            int last = --this.fCount;
            if (idx != last) {
                this.fX[idx] = this.fX[last];
                this.fY[idx] = this.fY[last];
                this.fZ[idx] = this.fZ[last];
                this.fVx[idx] = this.fVx[last];
                this.fVy[idx] = this.fVy[last];
                this.fVz[idx] = this.fVz[last];
                this.fVterm[idx] = this.fVterm[last];
                this.fSize[idx] = this.fSize[last];
                this.fRx[idx] = this.fRx[last];
                this.fRy[idx] = this.fRy[last];
                this.fRz[idx] = this.fRz[last];
                this.fWrx[idx] = this.fWrx[last];
                this.fWry[idx] = this.fWry[last];
                this.fWrz[idx] = this.fWrz[last];
                this.fType[idx] = this.fType[last];
            }
        }

        void removeGround(int idx) {
            int last = --this.gCount;
            if (idx != last) {
                this.gX[idx] = this.gX[last];
                this.gY[idx] = this.gY[last];
                this.gZ[idx] = this.gZ[last];
                this.gVx[idx] = this.gVx[last];
                this.gVy[idx] = this.gVy[last];
                this.gVz[idx] = this.gVz[last];
                this.gSize[idx] = this.gSize[last];
                this.gRx[idx] = this.gRx[last];
                this.gRy[idx] = this.gRy[last];
                this.gRz[idx] = this.gRz[last];
                this.gState[idx] = this.gState[last];
                this.gTimer[idx] = this.gTimer[last];
                this.gType[idx] = this.gType[last];
            }
        }
    }
}
