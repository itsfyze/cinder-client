package dev.cinder.visuals;

import org.joml.Quaternionf;
import org.joml.Vector3f;

final class InspectKeyframes {
    private InspectKeyframes() {}

    // Recovered Prestige4 pY sword tables, with normalized timestamps.
    private static final float[][] CLEAN = {
        {0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
        {0.055F, 0.015F, -0.04F, -0.018F, 6.0F, 6.0F, -5.0F, 0.0F, -4.0F},
        {0.17F, -0.195F, 0.143F, -0.105F, -28.0F, -72.0F, -12.0F, -10.0F, -8.0F},
        {0.3F, -0.24F, 0.255F, -0.19F, -28.0F, -91.0F, -20.0F, -24.0F, -18.0F},
        {0.395F, -0.205F, 0.34F, -0.205F, -22.0F, -82.0F, -12.0F, 90.0F, 65.0F},
        {0.425F, -0.22F, 0.32F, -0.185F, -25.0F, -87.0F, -18.0F, 78.0F, 53.0F},
        {0.53F, -0.268F, 0.305F, -0.16F, -26.0F, -89.0F, -16.0F, 76.0F, 50.0F},
        {0.625F, -0.228F, 0.23F, -0.185F, -32.0F, -74.0F, -28.0F, -24.0F, -30.0F},
        {0.658F, -0.216F, 0.218F, -0.168F, -28.0F, -80.0F, -18.0F, -10.0F, -14.0F},
        {0.78F, -0.25F, 0.23F, -0.135F, -28.0F, -84.0F, -12.0F, -8.0F, -8.0F},
        {0.86F, -0.182F, 0.15F, -0.091F, -30.0F, -74.0F, -4.0F, 0.0F, 8.0F},
        {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F}
    };

    private static final float[][] TWIRL = {
        {0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
        {0.055F, 0.023F, -0.06F, -0.025F, 8.0F, 8.0F, -8.0F, 0.0F, -6.0F},
        {0.17F, -0.234F, 0.154F, -0.127F, -34.0F, -82.0F, -16.0F, -12.0F, -12.0F},
        {0.27F, -0.27F, 0.3F, -0.224F, -32.0F, -94.0F, -30.0F, -28.0F, -24.0F},
        {0.36F, -0.19F, 0.57F, -0.25F, -20.0F, -86.0F, -12.0F, 165.0F, 26.0F},
        {0.385F, -0.218F, 0.55F, -0.228F, -23.0F, -89.0F, -18.0F, 151.0F, 16.0F},
        {0.465F, -0.278F, 0.54F, -0.215F, -24.0F, -88.0F, -16.0F, 149.0F, 18.0F},
        {0.56F, -0.22F, 0.32F, -0.238F, -30.0F, -78.0F, -26.0F, 377.0F, 32.0F},
        {0.586F, -0.242F, 0.295F, -0.215F, -34.0F, -85.0F, -18.0F, 360.0F, 16.0F},
        {0.7F, -0.28F, 0.29F, -0.18F, -32.0F, -88.0F, -14.0F, 358.0F, 12.0F},
        {0.79F, -0.248F, 0.235F, -0.16F, -34.0F, -80.0F, -10.0F, 364.0F, 24.0F},
        {0.87F, -0.208F, 0.163F, -0.109F, -36.0F, -82.0F, -4.0F, 360.0F, 8.0F},
        {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F}
    };

    private static final float[][] SHOWCASE = {
        {0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
        {0.05F, 0.026F, -0.07F, -0.028F, 10.0F, 8.0F, -10.0F, 0.0F, -8.0F},
        {0.16F, -0.247F, 0.16F, -0.137F, -34.0F, -82.0F, -18.0F, -18.0F, -14.0F},
        {0.265F, -0.286F, 0.3F, -0.245F, -30.0F, -96.0F, -34.0F, -24.0F, -30.0F},
        {0.32F, -0.19F, 0.57F, -0.27F, -20.0F, -86.0F, -12.0F, 162.0F, 28.0F},
        {0.337F, -0.218F, 0.546F, -0.245F, -24.0F, -89.0F, -20.0F, 148.0F, 17.0F},
        {0.395F, -0.28F, 0.538F, -0.23F, -25.0F, -91.0F, -18.0F, 146.0F, 18.0F},
        {0.455F, -0.225F, 0.325F, -0.25F, -28.0F, -80.0F, -28.0F, 378.0F, 86.0F},
        {0.472F, -0.246F, 0.304F, -0.232F, -32.0F, -86.0F, -18.0F, 361.0F, 72.0F},
        {0.53F, -0.175F, 0.565F, -0.273F, -20.0F, -82.0F, -12.0F, 551.0F, 206.0F},
        {0.547F, -0.205F, 0.543F, -0.25F, -24.0F, -88.0F, -20.0F, 535.0F, 190.0F},
        {0.607F, -0.24F, 0.315F, -0.248F, -30.0F, -80.0F, -26.0F, 740.0F, 376.0F},
        {0.625F, -0.26F, 0.292F, -0.225F, -35.0F, -88.0F, -18.0F, 722.0F, 361.0F},
        {0.73F, -0.29F, 0.305F, -0.19F, -33.0F, -90.0F, -12.0F, 720.0F, 360.0F},
        {0.82F, -0.25F, 0.235F, -0.16F, -36.0F, -84.0F, -8.0F, 725.0F, 368.0F},
        {0.89F, -0.215F, 0.163F, -0.118F, -38.0F, -84.0F, -4.0F, 720.0F, 360.0F},
        {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F}
    };

    private static final float[][] BUTTERFLY = {
        {0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
        {0.04F, 0.02F, -0.05F, -0.024F, 8.0F, 8.0F, -8.0F, 0.0F, -6.0F},
        {0.125F, -0.23F, 0.17F, -0.13F, -34.0F, -82.0F, -16.0F, -14.0F, -12.0F},
        {0.19F, -0.278F, 0.3F, -0.224F, -32.0F, -94.0F, -28.0F, -32.0F, -24.0F},
        {0.24F, -0.19F, 0.575F, -0.245F, -20.0F, -86.0F, -12.0F, 164.0F, 24.0F},
        {0.255F, -0.22F, 0.549F, -0.222F, -24.0F, -89.0F, -18.0F, 150.0F, 18.0F},
        {0.305F, -0.278F, 0.54F, -0.205F, -24.0F, -88.0F, -16.0F, 148.0F, 18.0F},
        {0.355F, -0.215F, 0.32F, -0.236F, -30.0F, -78.0F, -26.0F, 378.0F, 24.0F},
        {0.37F, -0.239F, 0.296F, -0.214F, -34.0F, -85.0F, -18.0F, 361.0F, 18.0F},
        {0.405F, -0.275F, 0.29F, -0.18F, -31.0F, -87.0F, -14.0F, 360.0F, 18.0F},
        {0.462F, -0.22F, 0.32F, -0.2F, -25.0F, -86.0F, -12.0F, 360.0F, 185.0F},
        {0.48F, -0.243F, 0.303F, -0.182F, -28.0F, -89.0F, -18.0F, 359.0F, 169.0F},
        {0.53F, -0.281F, 0.325F, -0.165F, -29.0F, -88.0F, -14.0F, 358.0F, 165.0F},
        {0.58F, -0.192F, 0.575F, -0.24F, -20.0F, -86.0F, -12.0F, 166.0F, 167.0F},
        {0.597F, -0.22F, 0.552F, -0.218F, -24.0F, -89.0F, -18.0F, 180.0F, 169.0F},
        {0.663F, -0.28F, 0.538F, -0.198F, -24.0F, -88.0F, -16.0F, 181.0F, 174.0F},
        {0.72F, -0.22F, 0.3F, -0.23F, -30.0F, -80.0F, -24.0F, 374.0F, 174.0F},
        {0.739F, -0.246F, 0.279F, -0.208F, -33.0F, -87.0F, -18.0F, 360.0F, 174.0F},
        {0.8F, -0.28F, 0.315F, -0.18F, -28.0F, -88.0F, -12.0F, 359.0F, 40.0F},
        {0.855F, -0.25F, 0.235F, -0.16F, -31.0F, -84.0F, -10.0F, 360.0F, 16.0F},
        {0.905F, -0.23F, 0.17F, -0.13F, -34.0F, -82.0F, -16.0F, 346.0F, -12.0F},
        {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F}
    };

    private static final float[][] ENCORE = {
        {0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
        {0.025F, 0.021F, -0.055F, -0.025F, 8.0F, 8.0F, -8.0F, 0.0F, -6.0F},
        {0.08F, -0.23F, 0.17F, -0.13F, -34.0F, -82.0F, -16.0F, -14.0F, -12.0F},
        {0.14F, -0.281F, 0.3F, -0.228F, -32.0F, -94.0F, -28.0F, -24.0F, -22.0F},
        {0.177F, -0.19F, 0.58F, -0.25F, -20.0F, -86.0F, -12.0F, 174.0F, 24.0F},
        {0.189F, -0.218F, 0.553F, -0.228F, -24.0F, -89.0F, -18.0F, 158.0F, 16.0F},
        {0.226F, -0.278F, 0.54F, -0.205F, -24.0F, -88.0F, -16.0F, 157.0F, 18.0F},
        {0.266F, -0.213F, 0.32F, -0.24F, -30.0F, -78.0F, -26.0F, 394.0F, 24.0F},
        {0.278F, -0.241F, 0.296F, -0.218F, -34.0F, -85.0F, -18.0F, 378.0F, 16.0F},
        {0.316F, -0.28F, 0.31F, -0.19F, -30.0F, -88.0F, -14.0F, 377.0F, 18.0F},
        {0.36F, -0.19F, 0.577F, -0.25F, -20.0F, -86.0F, -12.0F, 570.0F, 26.0F},
        {0.371F, -0.218F, 0.552F, -0.228F, -24.0F, -89.0F, -18.0F, 554.0F, 18.0F},
        {0.409F, -0.212F, 0.32F, -0.24F, -30.0F, -78.0F, -26.0F, 751.0F, 24.0F},
        {0.421F, -0.24F, 0.296F, -0.218F, -34.0F, -85.0F, -18.0F, 736.0F, 18.0F},
        {0.47F, -0.28F, 0.31F, -0.19F, -28.0F, -88.0F, -12.0F, 734.0F, 48.0F},
        {0.515F, -0.22F, 0.335F, -0.21F, -24.0F, -86.0F, -12.0F, 734.0F, 198.0F},
        {0.527F, -0.242F, 0.315F, -0.19F, -28.0F, -89.0F, -18.0F, 733.0F, 184.0F},
        {0.56F, -0.28F, 0.33F, -0.175F, -28.0F, -87.0F, -12.0F, 731.0F, 181.0F},
        {0.595F, -0.225F, 0.315F, -0.2F, -26.0F, -85.0F, -14.0F, 730.0F, 180.0F},
        {0.638F, -0.19F, 0.575F, -0.25F, -20.0F, -86.0F, -12.0F, 522.0F, 180.0F},
        {0.65F, -0.218F, 0.55F, -0.228F, -24.0F, -89.0F, -18.0F, 536.0F, 180.0F},
        {0.69F, -0.216F, 0.3F, -0.24F, -30.0F, -78.0F, -26.0F, 345.0F, 180.0F},
        {0.702F, -0.243F, 0.279F, -0.218F, -34.0F, -85.0F, -18.0F, 360.0F, 180.0F},
        {0.742F, -0.275F, 0.32F, -0.19F, -26.0F, -88.0F, -12.0F, 360.0F, -14.0F},
        {0.754F, -0.251F, 0.301F, -0.171F, -30.0F, -86.0F, -16.0F, 360.0F, 0.0F},
        {0.792F, -0.19F, 0.578F, -0.245F, -20.0F, -86.0F, -12.0F, 180.0F, 8.0F},
        {0.804F, -0.218F, 0.553F, -0.223F, -24.0F, -89.0F, -18.0F, 196.0F, 10.0F},
        {0.84F, -0.28F, 0.54F, -0.2F, -24.0F, -88.0F, -16.0F, 198.0F, 12.0F},
        {0.88F, -0.214F, 0.3F, -0.232F, -30.0F, -78.0F, -26.0F, 378.0F, 16.0F},
        {0.891F, -0.241F, 0.278F, -0.21F, -34.0F, -85.0F, -18.0F, 364.0F, 4.0F},
        {0.926F, -0.23F, 0.17F, -0.13F, -34.0F, -82.0F, -16.0F, 346.0F, -12.0F},
        {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F}
    };

    private static final float[][] HELIX = {
        {0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
        {0.03F, 0.022F, -0.05F, -0.025F, 10.0F, 8.0F, -8.0F, 0.0F, -6.0F},
        {0.08F, -0.25F, 0.17F, -0.19F, -30.0F, -84.0F, -18.0F, -14.0F, -12.0F},
        {0.115F, -0.285F, 0.28F, -0.25F, -32.0F, -94.0F, -25.0F, -26.0F, -18.0F},
        {0.155F, -0.2F, 0.55F, -0.3F, -20.0F, -86.0F, -12.0F, 168.0F, 24.0F},
        {0.169F, -0.225F, 0.529F, -0.28F, -24.0F, -89.0F, -18.0F, 154.0F, 16.0F},
        {0.195F, -0.28F, 0.53F, -0.26F, -24.0F, -88.0F, -16.0F, 152.0F, 48.0F},
        {0.231F, -0.23F, 0.31F, -0.29F, -30.0F, -80.0F, -24.0F, 375.0F, 24.0F},
        {0.245F, -0.252F, 0.29F, -0.27F, -33.0F, -87.0F, -18.0F, 360.0F, 18.0F},
        {0.25F, -0.28F, 0.315F, -0.38F, -24.0F, -87.0F, -12.0F, 360.0F, 18.0F},
        {0.34F, -0.3F, 0.32F, -0.38F, -24.0F, -87.0F, -12.0F, 360.0F, 18.0F},
        {0.42F, -0.27F, 0.31F, -0.36F, -25.0F, -87.0F, -14.0F, 360.0F, 18.0F},
        {0.444F, -0.285F, 0.245F, -0.36F, -30.0F, -85.0F, -26.0F, 346.0F, 14.0F},
        {0.482F, -0.235F, 0.5F, -0.47F, -22.0F, -88.0F, -12.0F, 552.0F, 24.0F},
        {0.52F, -0.19F, 0.24F, -0.4F, -30.0F, -81.0F, -26.0F, 735.0F, 20.0F},
        {0.536F, -0.22F, 0.215F, -0.37F, -34.0F, -86.0F, -20.0F, 720.0F, 14.0F},
        {0.55F, -0.34F, 0.28F, -0.4F, -28.0F, -66.0F, -40.0F, 720.0F, 96.0F},
        {0.62F, -0.385F, 0.3F, -0.41F, -28.0F, -66.0F, -40.0F, 720.0F, 96.0F},
        {0.68F, -0.34F, 0.28F, -0.38F, -28.0F, -66.0F, -40.0F, 720.0F, 96.0F},
        {0.701F, -0.36F, 0.23F, -0.35F, -34.0F, -90.0F, -28.0F, 704.0F, 48.0F},
        {0.742F, -0.24F, 0.56F, -0.32F, -20.0F, -86.0F, -12.0F, 526.0F, 172.0F},
        {0.756F, -0.265F, 0.536F, -0.3F, -24.0F, -89.0F, -18.0F, 540.0F, 166.0F},
        {0.796F, -0.23F, 0.3F, -0.29F, -30.0F, -78.0F, -24.0F, 738.0F, 174.0F},
        {0.81F, -0.254F, 0.28F, -0.27F, -33.0F, -85.0F, -18.0F, 722.0F, 174.0F},
        {0.846F, -0.29F, 0.34F, -0.25F, -24.0F, -86.0F, -12.0F, 721.0F, 365.0F},
        {0.86F, -0.267F, 0.318F, -0.23F, -28.0F, -89.0F, -18.0F, 720.0F, 350.0F},
        {0.893F, -0.205F, 0.55F, -0.3F, -20.0F, -86.0F, -12.0F, 526.0F, 350.0F},
        {0.907F, -0.23F, 0.526F, -0.278F, -24.0F, -89.0F, -18.0F, 540.0F, 350.0F},
        {0.935F, -0.225F, 0.31F, -0.26F, -30.0F, -80.0F, -24.0F, 374.0F, 354.0F},
        {0.949F, -0.25F, 0.29F, -0.24F, -33.0F, -86.0F, -18.0F, 360.0F, 348.0F},
        {0.97F, -0.25F, 0.17F, -0.19F, -30.0F, -84.0F, -18.0F, 346.0F, 348.0F},
        {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F}
    };

    static void apply(InspectModule.Variation mode, double progress, int side, float equip, boolean sword, boolean block,
                      net.minecraft.client.util.math.MatrixStack matrices) {
        float[] pose = new float[8];
        boolean palmSpin = mode == InspectModule.Variation.PALM_SPIN;
        float secondaryRoll = 0;
        float secondaryPitch = 0;
        var rotation = new Quaternionf();
        if (palmSpin) {
            palm(progress, block, pose);
            float envelope = (float) (smooth(progress / .2) * smooth((1 - progress) / .2));
            rotation.rotationY(rad(side * 18 * envelope)).rotateX(rad(20 * envelope))
                .rotateZ(rad(side * pose[7])).rotateY(rad(side * (sword ? 90 : 0) * envelope));
        } else {
            float[][] frames = switch (mode) {
                case CLEAN -> CLEAN;
                case TWIRL -> TWIRL;
                case SHOWCASE -> SHOWCASE;
                case BUTTERFLY -> BUTTERFLY;
                case ENCORE -> ENCORE;
                case HELIX, OCTANE -> HELIX;
                default -> throw new IllegalArgumentException(mode.name());
            };
            sample(frames, progress, pose);
            if (mode == InspectModule.Variation.HELIX || mode == InspectModule.Variation.OCTANE) {
                double start = progress <= .42 ? .25 : .55;
                double end = progress <= .42 ? .42 : .68;
                if (progress >= start && progress <= end) {
                    double t = (progress - start) / (end - start);
                    secondaryRoll = (float) ((start == .25 ? 720 : -360) * spinEase(t));
                    double angle = rad(secondaryRoll);
                    secondaryPitch = (float) (13 * Math.sin(angle) * Math.sin(Math.PI * t));
                    pose[0] += (float) (.017 * Math.sin(angle));
                    pose[1] += (float) (.012 * (Math.cos(angle) - 1));
                }
            }
            float[] last = frames[frames.length - 2];
            if (progress > last[0]) {
                swordRotation(rotation, side, last[4], last[5], last[6], last[7], last[8]);
                rotation.slerp(new Quaternionf(), (float) smooth((progress - last[0]) / (1 - last[0])));
            } else {
                swordRotation(rotation, side, pose[3] + secondaryPitch, pose[4], pose[5], pose[6], pose[7]);
                if (secondaryRoll != 0) rotation.premul(new Quaternionf().rotationZ(rad(side * secondaryRoll)));
            }
        }
        var pivot = palmSpin && block ? new Vector3f(0, -.2f, 0) : new Vector3f(side * .070625f, -.0824f, -.0322f);
        var correction = rotation.transform(new Vector3f(pivot)).negate().add(pivot);
        float baseX = side * .56f;
        float baseY = -.52f - .6f * equip;
        matrices.translate(baseX + side * pose[0] + correction.x, baseY + pose[1] + correction.y,
            -.72f + pose[2] + correction.z);
        matrices.multiply(rotation);
        matrices.translate(-baseX, -baseY, .72f);
    }

    private static void swordRotation(Quaternionf out, int side, float pitch, float yaw, float roll,
                                      float pitchSpin, float axisSpin) {
        out.rotationY(rad(side * yaw)).rotateZ(rad(side * roll)).rotateX(rad(pitch + pitchSpin))
            .rotateAxis(rad(side * axisSpin), 0, .9396926f, .34202015f);
    }

    private static void sample(float[][] frames, double progress, float[] pose) {
        int index = 0;
        while (index < frames.length - 2 && progress > frames[index + 1][0]) index++;
        float[] from = frames[index];
        float[] to = frames[index + 1];
        double width = to[0] - from[0];
        double t = Math.clamp((progress - from[0]) / width, 0, 1);
        double squared = t * t;
        double cubed = squared * t;
        for (int column = 1; column <= pose.length; column++) {
            double difference = to[column] - from[column];
            pose[column - 1] = (float) (column <= 3
                ? from[column] + (3 * squared - 2 * cubed) * difference
                    + width * ((cubed - 2 * squared + t) * tangent(frames, index, column)
                        + (cubed - squared) * tangent(frames, index + 1, column))
                : from[column] + difference * (column >= 7 && Math.abs(difference) >= 55 ? spinEase(t) : smooth(t)));
        }
    }

    private static double tangent(float[][] frames, int index, int column) {
        if (index == 0 || index == frames.length - 1) return 0;
        float[] a = frames[index - 1], b = frames[index], c = frames[index + 1];
        double before = b[0] - a[0], after = c[0] - b[0];
        double left = (b[column] - a[column]) / before, right = (c[column] - b[column]) / after;
        if (left * right <= 0) return 0;
        return 3 * (before + after) / ((2 * after + before) / left + (after + 2 * before) / right);
    }

    private static void palm(double t, boolean block, float[] pose) {
        double spin;
        if (t < .2) {
            double u = t / .2;
            spin = 48 * (u * u * u - u * u);
        } else if (t <= .8) {
            double u = (t - .2) / .6;
            double eased = 1 - Math.pow(1 - u, 7) * (1 + 7 * u + 28 * u * u);
            spin = 720 * (.2 * u + .8 * eased);
        } else {
            double u = (t - .8) / .2;
            spin = 720 + 48 * u * (1 - u) * (1 - u);
        }
        double envelope = smooth(t / .2) * smooth((1 - t) / .2);
        double angle = Math.toRadians(spin);
        pose[0] = (float) (((block ? -.29 : -.36) + .04 * Math.sin(angle)) * envelope);
        pose[1] = (float) (((block ? .45 : .35) + .03 * Math.cos(angle)) * envelope);
        pose[2] = (float) ((-.5 + .015 * Math.sin(angle)) * envelope);
        pose[7] = (float) spin;
    }

    private static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * t * (t * (6 * t - 15) + 10);
    }

    private static double spinEase(double t) {
        return t * t * t * (35 + t * (-105 + t * (126 + t * (-70 + 15 * t))));
    }

    private static float rad(float degrees) {
        return (float) Math.toRadians(degrees);
    }
}
