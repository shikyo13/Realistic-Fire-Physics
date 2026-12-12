package com.zerotheabsolute.realisticfirephysics.client;

import com.mojang.blaze3d.vertex.VertexConsumer;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;

/** Overlapping curved plumes span neighboring fuel surfaces independently of block boundaries. */
final class JoinedFlames {
    static final JoinedFlames WORLD = new JoinedFlames();
    private static final double BUCKET = 1, LINK_DISTANCE = .95;
    private static final double LINK_DISTANCE_SQUARED = LINK_DISTANCE * LINK_DISTANCE;
    private static final double MAX_VERTICAL_STEP = .36, MAX_NEIGHBOR_ALIGNMENT = -.2;
    private static final double MIN_JOIN_HEIGHT = .18, MAX_SPAN_HEIGHT_RATIO = 3;
    private final FlameFold lower = new FlameFold(), upper = new FlameFold();
    private static final double COLUMN_RADIUS = .22, COLUMN_STEP = .68;
    private static final double ISOLATED_GROUND_DENSITY = 1.15;
    private static final double CONNECTED_GROUND_DENSITY = 1.45;
    private static final double COVERAGE_GAIN = 1.25;
    private static final float BRIDGE_HEAT = .90f;
    private final IntArrayList neighbors = new IntArrayList(16);
    private final IntArrayList verticalOrder = new IntArrayList();
    private static final float CONNECTION_OPACITY = .30f;
    private static final double CONNECTION_HEIGHT = .22;
    private static final float CONNECTION_TEXTURE_INSET = .16f;
    private final ArrayList<Node> nodes = new ArrayList<>();
    private final Node bridge = new Node();
    private final ArrayList<IntArrayList> buckets = new ArrayList<>();
    private final Long2ObjectOpenHashMap<IntArrayList> grid = new Long2ObjectOpenHashMap<>();
    // Bucket coordinates in creation order (x, y, z per bucket), used to build the dense index.
    private final IntArrayList bucketCoordinates = new IntArrayList();

    /**
     * Linking probes up to 27 neighboring buckets for every plume, every frame. When this frame's
     * buckets fit in a bounded box, those probes read a flat array instead of hashing; otherwise
     * they fall back to the map. Both return the same bucket lists in the same order.
     */
    private static final int MAX_DENSE_BUCKETS = 1 << 18;

    private IntArrayList[] dense = new IntArrayList[0];
    private int denseMinX, denseMinY, denseMinZ, denseSizeX, denseSizeY, denseSizeZ;
    private boolean denseActive;

    /** Tests disable the dense index to compare it with the map-only lookup. */
    boolean denseIndexEnabled = true;

    private int size, usedBuckets;
    private boolean linked;
    private final BufferedMesh frameMesh = new BufferedMesh(1 << 20);

    private static final class Node {
        double x, y, z, width, sourceWidth, height, sourceHeight, upX, upZ;
        double thickness, normalX, normalZ, overhang;
        boolean vertical, merged;
        float heat, sourceHeat, seed;
        int first = -1, second = -1;
    }

    void clear() {
        size = usedBuckets = 0;
        linked = false;
        denseActive = false;
        grid.clear();
        bucketCoordinates.clear();
    }

    void add(
            double x,
            double y,
            double z,
            double width,
            double height,
            Vec3 up,
            float seed,
            float heat) {
        add(x, y, z, width, height, up, seed, heat, false);
    }

    void add(
            double x,
            double y,
            double z,
            double width,
            double height,
            Vec3 up,
            float seed,
            float heat,
            boolean vertical) {
        addSurface(x, y, z, width, height, up.x, up.z, seed, heat, vertical, 0, 0, 0);
    }

    void addSurface(
            double x,
            double y,
            double z,
            double width,
            double height,
            double upX,
            double upZ,
            float seed,
            float heat,
            boolean vertical,
            double normalX,
            double normalY,
            double normalZ) {
        if (heat <= .01 || height < .025) return;
        linked = false;
        denseActive = false;
        Node node;
        if (size == nodes.size()) {
            node = new Node();
            nodes.add(node);
        } else node = nodes.get(size);
        node.x = x;
        node.y = y;
        node.z = z;
        node.width = node.sourceWidth = width;
        node.height = node.sourceHeight = height;
        node.vertical = vertical;
        node.thickness = vertical ? 1 : FlameWave.bandThickness(x, z);
        node.merged = false;
        node.normalX = normalX;
        node.normalZ = normalZ;
        node.overhang = Math.max(0, -normalY);
        double inward = Math.min(0, upX * normalX + upZ * normalZ);
        node.upX = upX - normalX * inward;
        node.upZ = upZ - normalZ * inward;
        node.seed = seed;
        node.heat = node.sourceHeat = heat;
        node.first = node.second = -1;
        int bx = (int) Math.floor(x / BUCKET);
        int by = (int) Math.floor(y / BUCKET);
        int bz = (int) Math.floor(z / BUCKET);
        long key = BlockPos.asLong(bx, by, bz);
        var list = grid.get(key);
        if (list == null) {
            if (usedBuckets == buckets.size()) buckets.add(new IntArrayList());
            list = buckets.get(usedBuckets++);
            list.clear();
            grid.put(key, list);
            bucketCoordinates.add(bx);
            bucketCoordinates.add(by);
            bucketCoordinates.add(bz);
        }
        list.add(size++);
    }

    private void indexBuckets() {
        denseActive = false;
        if (usedBuckets == 0 || !denseIndexEnabled) return;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int i = 0; i < usedBuckets; i++) {
            int x = bucketCoordinates.getInt(3 * i);
            int y = bucketCoordinates.getInt(3 * i + 1);
            int z = bucketCoordinates.getInt(3 * i + 2);
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
            minZ = Math.min(minZ, z);
            maxZ = Math.max(maxZ, z);
        }
        long sizeX = (long) maxX - minX + 1, sizeY = (long) maxY - minY + 1;
        long sizeZ = (long) maxZ - minZ + 1, volume = sizeX * sizeY * sizeZ;
        if (volume > MAX_DENSE_BUCKETS) return;
        if (dense.length < volume) dense = new IntArrayList[(int) volume];
        else java.util.Arrays.fill(dense, 0, (int) volume, null);
        denseMinX = minX;
        denseMinY = minY;
        denseMinZ = minZ;
        denseSizeX = (int) sizeX;
        denseSizeY = (int) sizeY;
        denseSizeZ = (int) sizeZ;
        for (int i = 0; i < usedBuckets; i++) {
            int x = bucketCoordinates.getInt(3 * i) - minX;
            int y = bucketCoordinates.getInt(3 * i + 1) - minY;
            int z = bucketCoordinates.getInt(3 * i + 2) - minZ;
            dense[(x * denseSizeY + y) * denseSizeZ + z] = buckets.get(i);
        }
        denseActive = true;
    }

    private IntArrayList bucket(int x, int y, int z) {
        if (!denseActive) return grid.get(BlockPos.asLong(x, y, z));
        x -= denseMinX;
        y -= denseMinY;
        z -= denseMinZ;
        if (x < 0 || y < 0 || z < 0 || x >= denseSizeX || y >= denseSizeY || z >= denseSizeZ)
            return null;
        return dense[(x * denseSizeY + y) * denseSizeZ + z];
    }

    void link() {
        if (linked) return;
        linked = true;
        indexBuckets();
        mergeVertical();
        for (int i = 0; i < size; i++) {
            var a = nodes.get(i);
            a.first = a.second = -1;
            if (!a.merged && a.height >= MIN_JOIN_HEIGHT) findLinks(i);
        }
    }

    int mergeVertical() {
        verticalOrder.clear();
        for (int i = 0; i < size; i++) {
            var node = nodes.get(i);
            node.height = node.sourceHeight;
            node.width = node.sourceWidth;
            node.heat = node.sourceHeat;
            node.merged = false;
            if (node.vertical) verticalOrder.add(i);
        }
        verticalOrder.sort((a, b) -> Double.compare(nodes.get(a).y, nodes.get(b).y));
        int remaining = size;
        for (int i = 0; i < verticalOrder.size(); i++) {
            var root = nodes.get(verticalOrder.getInt(i));
            if (root.merged || root.height < MIN_JOIN_HEIGHT) continue;
            var tip = root;
            int limit = root.seed < .3f ? 2 : 3;
            for (int count = 1; count < limit; count++) {
                int above = above(tip);
                if (above < 0) break;
                tip = nodes.get(above);
                tip.merged = true;
                root.height = Math.max(root.height, tip.y - root.y + tip.height);
                root.heat = Math.max(root.heat, tip.heat);
                root.width = root.sourceWidth * Math.sqrt(count + 1) * .9;
                remaining--;
            }
        }
        return remaining;
    }

    private int above(Node root) {
        int result = -1;
        double best = COLUMN_STEP;
        int minX = (int) Math.floor((root.x - COLUMN_RADIUS) / BUCKET);
        int maxX = (int) Math.floor((root.x + COLUMN_RADIUS) / BUCKET);
        int minY = (int) Math.floor((root.y + .12) / BUCKET);
        int maxY = (int) Math.floor((root.y + COLUMN_STEP) / BUCKET);
        int minZ = (int) Math.floor((root.z - COLUMN_RADIUS) / BUCKET);
        int maxZ = (int) Math.floor((root.z + COLUMN_RADIUS) / BUCKET);
        for (int y = minY; y <= maxY; y++)
            for (int x = minX; x <= maxX; x++)
                for (int z = minZ; z <= maxZ; z++) {
                    var bucket = bucket(x, y, z);
                    if (bucket == null) continue;
                    for (int i = 0; i < bucket.size(); i++) {
                        int index = bucket.getInt(i);
                        var node = nodes.get(index);
                        double dy = node.y - root.y, dx = node.x - root.x, dz = node.z - root.z;
                        if (!node.vertical
                                || node.merged
                                || node.height < MIN_JOIN_HEIGHT
                                || dy < .12
                                || dy > best
                                || dx * dx + dz * dz > COLUMN_RADIUS * COLUMN_RADIUS) continue;
                        best = dy;
                        result = index;
                    }
                }
        return result;
    }

    int firstLink(int index) {
        return nodes.get(index).first;
    }

    int secondLink(int index) {
        return nodes.get(index).second;
    }

    boolean merged(int index) {
        return nodes.get(index).merged;
    }

    boolean connected(int a, int b) {
        return nodes.get(a).first == b || nodes.get(a).second == b;
    }

    private void findLinks(int index) {
        var a = nodes.get(index);
        neighbors.clear();
        double best = LINK_DISTANCE_SQUARED;
        int minX = (int) Math.floor((a.x - LINK_DISTANCE) / BUCKET);
        int maxX = (int) Math.floor((a.x + LINK_DISTANCE) / BUCKET);
        int minY = (int) Math.floor((a.y - MAX_VERTICAL_STEP) / BUCKET);
        int maxY = (int) Math.floor((a.y + MAX_VERTICAL_STEP) / BUCKET);
        int minZ = (int) Math.floor((a.z - LINK_DISTANCE) / BUCKET);
        int maxZ = (int) Math.floor((a.z + LINK_DISTANCE) / BUCKET);
        for (int dy = minY; dy <= maxY; dy++)
            for (int dx = minX; dx <= maxX; dx++)
                for (int dz = minZ; dz <= maxZ; dz++) {
                    var bucket = bucket(dx, dy, dz);
                    if (bucket == null) continue;
                    for (int k = 0; k < bucket.size(); k++) {
                        int j = bucket.getInt(k);
                        if (j == index) continue;
                        var b = nodes.get(j);
                        if (b.merged || b.height < MIN_JOIN_HEIGHT) continue;
                        double x = b.x - a.x, z = b.z - a.z, y = b.y - a.y, d = x * x + z * z;
                        if (Math.abs(y) > MAX_VERTICAL_STEP
                                || d < .015
                                || d > LINK_DISTANCE_SQUARED) continue;
                        neighbors.add(j);
                        if (d <= best) {
                            a.first = j;
                            best = d;
                        }
                    }
                }
        // The second arm must point away from the first. Keep scan order for equal distances.
        if (neighbors.size() < 2) return;
        var other = nodes.get(a.first);
        double ox = other.x - a.x, oz = other.z - a.z, lengthSquared = ox * ox + oz * oz;
        best = LINK_DISTANCE_SQUARED;
        for (int k = 0; k < neighbors.size(); k++) {
            int j = neighbors.getInt(k);
            if (j == a.first) continue;
            var b = nodes.get(j);
            double x = b.x - a.x, z = b.z - a.z, d = x * x + z * z;
            if (d > best) continue;
            double dot = x * ox + z * oz;
            if (dot >= 0 || dot / Math.sqrt(d * lengthSquared) > MAX_NEIGHBOR_ALIGNMENT) continue;
            a.second = j;
            best = d;
        }
    }

    void release() {
        clear();
        frameMesh.close();
        nodes.clear();
        nodes.trimToSize();
        buckets.clear();
        buckets.trimToSize();
        bucketCoordinates.clear();
        bucketCoordinates.trim();
        dense = new IntArrayList[0];
        denseActive = false;
        verticalOrder.clear();
        verticalOrder.trim();
        neighbors.clear();
        neighbors.trim();
        grid.trim();
    }

    void render(Vec3 camera, Vec3 right, boolean reflection, boolean reuseFrame) {
        if (size == 0) {
            frameMesh.close();
            return;
        }
        var type =
                reflection
                        ? ShaderPackRendering.SURFACE_FLAME_CORE
                        : reuseFrame
                                ? ShaderPackRendering.SURFACE_FLAME
                                : FireRenderTypes.SURFACE_FLAME;
        if (!reuseFrame) {
            link();
            var builder = frameMesh.begin(type);
            emitFlames(builder, camera, right);
            frameMesh.upload(builder, type);
        }
        frameMesh.draw(type);
    }

    private void emitFlames(VertexConsumer vertices, Vec3 camera, Vec3 right) {
        double seconds = ShaderPackRendering.seconds();
        for (int i = 0; i < size; i++) {
            var b = nodes.get(i);
            if (b.merged) continue;
            if (b.first >= 0 && b.first < i && connected(b.first, i))
                connect(vertices, camera, nodes.get(b.first), b, seconds);
            if (b.second >= 0 && b.second < i && connected(b.second, i))
                connect(vertices, camera, nodes.get(b.second), b, seconds);
            var a = b.first < 0 ? null : nodes.get(b.first);
            var c = b.second < 0 ? null : nodes.get(b.second);
            double tx = a == null ? right.x : c == null ? b.x - a.x : c.x - a.x;
            double tz = a == null ? right.z : c == null ? b.z - a.z : c.z - a.z;
            double length = Math.sqrt(tx * tx + tz * tz);
            tx /= Math.max(.001, length);
            tz /= Math.max(.001, length);
            boolean isolated = a == null && !b.vertical;
            double span =
                    isolated
                            ? b.width * ISOLATED_GROUND_DENSITY * COVERAGE_GAIN
                            : Math.min(
                                            b.height * MAX_SPAN_HEIGHT_RATIO,
                                            Math.max(b.width, a == null ? b.width : length * .9)
                                                    * (b.vertical ? 1 : CONNECTED_GROUND_DENSITY))
                                    * (b.vertical ? 1 : COVERAGE_GAIN);
            sheet(vertices, camera, seconds, b, tx, tz, span, isolated ? b.heat : b.heat * .85f);

            // Keep the flame visible along its edge and give single roots a crossing tongue.
            double facing = Math.abs(tx * right.x + tz * right.z);
            if (isolated || facing < .65)
                FlameGeometry.billboard(
                        vertices,
                        camera,
                        true,
                        b.x,
                        b.y + (isolated ? .015 : 0),
                        b.z,
                        b.width * b.thickness * (isolated ? .72 * ISOLATED_GROUND_DENSITY : .9),
                        b.height * (isolated ? .88 : .85),
                        isolated ? new Vec3(right.z, 0, -right.x) : right,
                        new Vec3(b.upX, 1, b.upZ),
                        b.seed,
                        b.heat * (isolated ? .6f : (float) (.65 - facing)),
                        false,
                        net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
        }
    }

    private void sheet(
            VertexConsumer out,
            Vec3 camera,
            double seconds,
            Node b,
            double tx,
            double tz,
            double span,
            float alpha) {
        double x = b.x - camera.x, y = b.y - camera.y, z = b.z - camera.z;
        double roll = FlameFold.roll(seconds, b.x, b.y, b.z);
        double eddy = FlameFold.eddy(seconds, b.x, b.y, b.z);
        // Under a ceiling only the leading curls emerge from the bed of hot gas.
        if (b.overhang > 0) alpha *= 1 - b.overhang * (.45 - .23 * eddy * roll);
        double lean = b.vertical ? Math.sqrt(b.sourceHeight * b.height) : b.height;
        double depth = b.thickness / (b.vertical ? 1 : COVERAGE_GAIN);
        // Vary texture travel around the local flow without drifting when a source moves.
        float phase = FlameWave.texturePhase(b.x, b.y, b.z, b.seed);
        int frame = ShaderPackRendering.frame(seconds, phase + (float) (.023 * roll + .016 * eddy));
        float left = b.seed < .5f ? 1 : 0;
        FlameFold lo = lower, hi = upper;
        lo.set(tx, tz, span, depth, b.height, b.upX, b.upZ, 0, roll, eddy, 0, 0);
        double wall = b.normalX * b.normalX + b.normalZ * b.normalZ;
        boolean attached = wall + b.overhang > 0;
        double drop = 0, slope = 0, spillX = 0, spillZ = 0;
        if (attached) {
            double fringe = .5 + .5 * Math.sin(18 * b.seed + 1.1 * roll - .7 * eddy);
            drop =
                    Math.min(.68, b.sourceHeight)
                            * (wall * (.08 + .52 * fringe) + b.overhang * (.04 + .44 * fringe));
            slope = (.29 * roll - .18 * eddy) * Math.min(span, .8) * (wall + b.overhang);
            spillX = b.overhang * (.38 * roll + .52 * b.upX);
            spillZ = b.overhang * (.38 * eddy + .52 * b.upZ);
            lo.drape(drop, slope, spillX, spillZ);
            lo.followSurface(b.normalX, b.normalZ);
        }
        int rows = b.vertical ? 3 : 2;
        for (int row = 1; row <= rows; row++) {
            double t = row / (double) rows;
            double bend = lean * t * (b.vertical ? t : .35 + .65 * t);
            hi.set(
                    tx,
                    tz,
                    span,
                    depth,
                    b.height,
                    b.upX,
                    b.upZ,
                    bend,
                    roll,
                    eddy,
                    b.seed * 2 - 1,
                    t);
            if (attached) {
                hi.drape(drop, slope, spillX, spillZ);
                hi.followSurface(b.normalX, b.normalZ);
            }
            vertex(
                    out,
                    x + lo.x - lo.sideX,
                    y + lo.y + lo.skirt - lo.skew,
                    z + lo.z - lo.sideZ,
                    left,
                    lo.v,
                    frame,
                    alpha);
            vertex(out, x + lo.ridgeX, y + lo.y, z + lo.ridgeZ, .5f, lo.v, frame, alpha);
            vertex(out, x + hi.ridgeX, y + hi.y, z + hi.ridgeZ, .5f, hi.v, frame, alpha);
            vertex(
                    out,
                    x + hi.x - hi.sideX,
                    y + hi.y + hi.skirt - hi.skew,
                    z + hi.z - hi.sideZ,
                    left,
                    hi.v,
                    frame,
                    alpha);
            vertex(out, x + lo.ridgeX, y + lo.y, z + lo.ridgeZ, .5f, lo.v, frame, alpha);
            vertex(
                    out,
                    x + lo.x + lo.sideX,
                    y + lo.y + lo.skirt + lo.skew,
                    z + lo.z + lo.sideZ,
                    1 - left,
                    lo.v,
                    frame,
                    alpha);
            vertex(
                    out,
                    x + hi.x + hi.sideX,
                    y + hi.y + hi.skirt + hi.skew,
                    z + hi.z + hi.sideZ,
                    1 - left,
                    hi.v,
                    frame,
                    alpha);
            vertex(out, x + hi.ridgeX, y + hi.y, z + hi.ridgeZ, .5f, hi.v, frame, alpha);
            FlameFold swap = lo;
            lo = hi;
            hi = swap;
        }
    }

    private static void vertex(
            VertexConsumer out,
            double x,
            double y,
            double z,
            float u,
            float v,
            int frame,
            float alpha) {
        ShaderPackRendering.animatedVertex(
                out, (float) x, (float) y, (float) z, u, v, frame, alpha);
    }

    private void connect(VertexConsumer vertex, Vec3 camera, Node a, Node b, double seconds) {
        double height = Math.min(CONNECTION_HEIGHT, Math.min(a.height, b.height) * .4);
        float textureRise = (float) (height / Math.min(a.height, b.height));
        float opacity = CONNECTION_OPACITY * Math.min(a.heat, b.heat);
        int frame =
                ShaderPackRendering.frame(
                        seconds,
                        FlameWave.texturePhase(
                                (a.x + b.x) * .5, (a.y + b.y) * .5, (a.z + b.z) * .5, a.seed));
        // Sample the flame's base instead of squeezing an entire flame into each low connection.
        float left = CONNECTION_TEXTURE_INSET, right = 1 - CONNECTION_TEXTURE_INSET;
        connectionVertex(vertex, camera, frame, a, left, 0, 0, opacity);
        connectionVertex(vertex, camera, frame, b, right, 0, 0, opacity);
        connectionVertex(vertex, camera, frame, b, right, textureRise, height, 0);
        connectionVertex(vertex, camera, frame, a, left, textureRise, height, 0);
        double dx = b.x - a.x, dz = b.z - a.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        bridge.x = (a.x + b.x) * .5;
        bridge.y = (a.y + b.y) * .5;
        bridge.z = (a.z + b.z) * .5;
        bridge.thickness = (a.thickness + b.thickness) * .5;
        bridge.seed = (a.seed + b.seed) * .5f;
        bridge.height =
                bridge.sourceHeight = Math.min(a.height, b.height) * (.58 + .26 * bridge.seed);
        bridge.normalX = (a.normalX + b.normalX) * .5;
        bridge.normalZ = (a.normalZ + b.normalZ) * .5;
        bridge.overhang = (a.overhang + b.overhang) * .5;
        bridge.upX = (a.upX + b.upX) * .5;
        bridge.upZ = (a.upZ + b.upZ) * .5;
        bridge.heat = Math.min(a.heat, b.heat) * BRIDGE_HEAT;
        double span =
                Math.min(distance * 1.15, bridge.height * MAX_SPAN_HEIGHT_RATIO) * COVERAGE_GAIN;
        sheet(
                vertex,
                camera,
                seconds,
                bridge,
                dx / distance,
                dz / distance,
                span,
                bridge.heat * .85f);
    }

    private static void connectionVertex(
            VertexConsumer vertex,
            Vec3 camera,
            int frame,
            Node node,
            float u,
            float v,
            double height,
            float opacity) {
        ShaderPackRendering.animatedVertex(
                vertex,
                (float) (node.x + node.upX * height - camera.x),
                (float) (node.y + height - camera.y),
                (float) (node.z + node.upZ * height - camera.z),
                u,
                v,
                frame,
                opacity);
    }
}
