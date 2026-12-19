package ru.recoin.api.mods.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;
import com.mojang.blaze3d.vertex.VertexFormat;
import lombok.experimental.UtilityClass;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import ru.recoin.api.mods.zakoopt.gl.RawVertices;
import ru.recoin.mixins.zakoopt.entity.ModelPartAccessor;
import ru.recoin.api.mods.zakoopt.particle.Workers;

@UtilityClass
public class ParallelModels {
	public final VertexFormat FORMAT = EntityFormat.FORMAT;
	public final int MIN_SUBMITS = 24;
	private final int STRIDE = FORMAT.getVertexSize();
	private final int FIELDS = 9;
	private final int PAGE = 1 << 20;

	private final Map<ModelPart, Flat> FLATS = new WeakHashMap<>();
	private final int BATCH = 4;
	// On small CPUs spinning workers can preempt the render thread or the integrated server.
	private final boolean INLINE = Runtime.getRuntime().availableProcessors() <= 4;
	private Job[] pool = new Job[0];
	private int built;
	private final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);
	private final List<Long> PAGES = new ArrayList<>();
	private final List<Integer> PAGE_SIZES = new ArrayList<>();
	private int page;
	private int pageUsed;
	private Workers.Stream stream;

	public boolean enabled() {
		return Features.PARALLEL_MODELS.on && !Features.ENTITY_ANIM_FREEZE.on;
	}

	public void begin(int submits) {
		built = 0;
		if (pool.length < submits) {
			pool = java.util.Arrays.copyOf(pool, Math.max(submits, pool.length * 2));
		}
		page = 0;
		pageUsed = 0;
		if (!INLINE) stream = Workers.idleStream(ParallelModels::buildBatch);
	}

	private void buildBatch(int index) {
		Scratch scratch = SCRATCH.get();
		int first = index * BATCH;
		for (int i = first; i < first + BATCH; i++) build(pool[i], scratch);
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public Job add(Model model, Object state, MatrixStack.Entry pose, int light, int overlay, int color, Sprite sprite) {
		model.setAngles(state);
		ModelPart root = model.getRootPart();
		Flat flat = FLATS.computeIfAbsent(root, Flat::new);
		int n = flat.parts.length;
		Job job = pool[built];
		if (job == null) pool[built] = job = new Job();
		job.flat = flat;
		job.matrix = pose;
		job.light = light;
		job.overlay = overlay;
		job.color = Integer.reverseBytes(Integer.rotateLeft(color, 8));
		job.sprite = sprite;
		if (job.flags.length < n) {
			job.pose = new float[n * FIELDS];
			job.flags = new byte[n];
		}
		int vertices = 0;
		for (int i = 0; i < n; ) {
			ModelPart p = i == 0 ? root : flat.parts[i];
			if (flat.empty[i] || !p.visible || (p.hidden && flat.end[i] == i + 1)) {
				job.flags[i] = 0;
				i = flat.end[i];
				continue;
			}
			int o = i * FIELDS;
			job.pose[o] = p.originX;
			job.pose[o + 1] = p.originY;
			job.pose[o + 2] = p.originZ;
			job.pose[o + 3] = p.pitch;
			job.pose[o + 4] = p.yaw;
			job.pose[o + 5] = p.roll;
			job.pose[o + 6] = p.xScale;
			job.pose[o + 7] = p.yScale;
			job.pose[o + 8] = p.zScale;
			job.flags[i] = (byte) (p.hidden ? 3 : 1);
			if (!p.hidden) {
				vertices += flat.vertices[i];
			}
			i++;
		}
		job.vertices = vertices;
		job.address = reserve(vertices * STRIDE);
		// Publish only complete batches. No worker reads a partially written job.
		built++;
		if (INLINE) {
			build(job, SCRATCH.get());
		} else if (built % BATCH == 0) {
			stream.publish(built / BATCH);
			if (built == BATCH * 3) stream.start(3);
		}
		return job;
	}

	public void end() {
		if (INLINE) return;
		Throwable error = stream.finish(built / BATCH);
		stream = null;
		if (error != null) {
			throw new RuntimeException("zakoopt parallel models", error);
		}
		for (int i = built - built % BATCH; i < built; i++) build(pool[i], SCRATCH.get());
	}

	public boolean emit(Job job, VertexConsumer consumer, MemoryStack stack) {
		if (job.vertices == 0) {
			return true;
		}
		if (!RawVertices.accepts(consumer, FORMAT)) {
			return false;
		}
		stack.push();
		try {
			RawVertices.push(consumer, stack, job.address, job.vertices, FORMAT);
		} finally {
			stack.pop();
		}
		return true;
	}

	private long reserve(int bytes) {
		if (page < PAGES.size() && pageUsed + bytes > PAGE_SIZES.get(page)) {
			page++;
			pageUsed = 0;
		}
		if (page == PAGES.size()) {
			int size = Math.max(PAGE, bytes);
			PAGES.add(MemoryUtil.nmemAlloc(size));
			PAGE_SIZES.add(size);
		} else if (bytes > PAGE_SIZES.get(page)) {
			MemoryUtil.nmemFree(PAGES.get(page));
			PAGES.set(page, MemoryUtil.nmemAlloc(bytes));
			PAGE_SIZES.set(page, bytes);
		}
		long address = PAGES.get(page) + pageUsed;
		pageUsed += bytes;
		return address;
	}

	private void build(Job job, Scratch s) {
		if (job.vertices == 0) return;
		s.poses.peek().copy(job.matrix);
		s.at = job.address;
		for (int i = 0; i < job.flat.parts.length; ) {
			i = part(job, s, i);
		}
	}

	private int normal(float c) {
		return (int) (MathHelper.clamp(c, -1.0F, 1.0F) * 127.0F) & 0xFF;
	}

	private int part(Job job, Scratch s, int i) {
		MatrixStack poses = s.poses;
		Flat flat = job.flat;
		int end = flat.end[i];
		if ((job.flags[i] & 1) == 0) {
			return end;
		}
		float[] p = job.pose;
		int o = i * FIELDS;
		boolean translate = p[o] != 0.0F || p[o + 1] != 0.0F || p[o + 2] != 0.0F;
		boolean rotate = p[o + 3] != 0.0F || p[o + 4] != 0.0F || p[o + 5] != 0.0F;
		boolean scale = p[o + 6] != 1.0F || p[o + 7] != 1.0F || p[o + 8] != 1.0F;
		// Identity nodes can read the parent pose. Children push before mutating it.
		boolean transformed = translate || rotate || scale;
		if (transformed) poses.push();
		if (translate) poses.translate(p[o] / 16.0F, p[o + 1] / 16.0F, p[o + 2] / 16.0F);
		if (rotate) {
			Quaternionf rotation = s.rotation.rotationZYX(p[o + 5], p[o + 4], p[o + 3]);
			poses.peek().getPositionMatrix().rotate(rotation);
			poses.peek().getNormalMatrix().rotate(rotation);
		}
		if (scale) {
			poses.scale(p[o + 6], p[o + 7], p[o + 8]);
		}
		if ((job.flags[i] & 2) == 0) {
			MatrixStack.Entry pose = poses.peek();
			Matrix4f matrix = pose.getPositionMatrix();
			Vector3f v = s.v;
			Sprite sprite = job.sprite;
			for (Cube cube : flat.cubes[i]) {
				float[] at = s.corners;
				if (at.length < cube.corners.length) {
					at = s.corners = new float[cube.corners.length];
				}
				for (int c = 0; c < cube.corners.length; c += 3) {
					matrix.transformPosition(cube.corners[c], cube.corners[c + 1], cube.corners[c + 2], v);
					at[c] = v.x();
					at[c + 1] = v.y();
					at[c + 2] = v.z();
				}
				int k = 0;
				for (int q = 0; q < cube.sizes.length; q++) {
					Vector3f n = pose.transformNormal(cube.normals[q * 3], cube.normals[q * 3 + 1], cube.normals[q * 3 + 2], v);
					int normal = normal(n.x()) | normal(n.y()) << 8 | normal(n.z()) << 16;
					for (int e = k + cube.sizes[q]; k < e; k++) {
						int c = cube.index[k] * 3;
						float u = cube.uv[k * 2], w = cube.uv[k * 2 + 1];
						if (sprite != null) {
							u = sprite.getFrameU(u);
							w = sprite.getFrameV(w);
						}
						long v0 = s.at;
						MemoryUtil.memPutFloat(v0, at[c]);
						MemoryUtil.memPutFloat(v0 + 4, at[c + 1]);
						MemoryUtil.memPutFloat(v0 + 8, at[c + 2]);
						MemoryUtil.memPutInt(v0 + 12, job.color);
						MemoryUtil.memPutFloat(v0 + 16, u);
						MemoryUtil.memPutFloat(v0 + 20, w);
						MemoryUtil.memPutInt(v0 + 24, job.overlay);
						MemoryUtil.memPutInt(v0 + 28, job.light);
						MemoryUtil.memPutInt(v0 + 32, normal);
						s.at += STRIDE;
					}
				}
			}
		}
		for (int c = i + 1; c < end; ) {
			c = part(job, s, c);
		}
		if (transformed) poses.pop();
		return end;
	}

	public final class Job {
		Flat flat;
		MatrixStack.Entry matrix;
		int light;
		int overlay;
		int color;
		Sprite sprite;
		float[] pose = new float[0];
		byte[] flags = new byte[0];
		int vertices;
		long address;
	}

	private final class Scratch {
		final MatrixStack poses = new MatrixStack();
		final Quaternionf rotation = new Quaternionf();
		final Vector3f v = new Vector3f();
		float[] corners = new float[24];
		long at;
	}

	private final class Cube {
		final float[] corners;
		final int[] index;
		final float[] uv;
		final float[] normals;
		final int[] sizes;

		Cube(ModelPart.Cuboid cube) {
			List<Float> corner = new ArrayList<>();
			List<Integer> idx = new ArrayList<>();
			List<Float> uvs = new ArrayList<>();
			normals = new float[cube.sides.length * 3];
			sizes = new int[cube.sides.length];
			for (int q = 0; q < cube.sides.length; q++) {
				ModelPart.Quad polygon = cube.sides[q];
				normals[q * 3] = polygon.direction().x();
				normals[q * 3 + 1] = polygon.direction().y();
				normals[q * 3 + 2] = polygon.direction().z();
				sizes[q] = polygon.vertices().length;
				for (ModelPart.Vertex vertex : polygon.vertices()) {
					int found = -1;
					for (int c = 0; c < corner.size(); c += 3) {
						if (corner.get(c) == vertex.worldX() && corner.get(c + 1) == vertex.worldY() && corner.get(c + 2) == vertex.worldZ()) {
							found = c / 3;
							break;
						}
					}
					if (found < 0) {
						found = corner.size() / 3;
						corner.add(vertex.worldX());
						corner.add(vertex.worldY());
						corner.add(vertex.worldZ());
					}
					idx.add(found);
					uvs.add(vertex.u());
					uvs.add(vertex.v());
				}
			}
			corners = new float[corner.size()];
			for (int c = 0; c < corners.length; c++) {
				corners[c] = corner.get(c);
			}
			index = idx.stream().mapToInt(Integer::intValue).toArray();
			uv = new float[uvs.size()];
			for (int c = 0; c < uv.length; c++) {
				uv[c] = uvs.get(c);
			}
		}
	}

	private final class Flat {
		final ModelPart[] parts;
		final int[] end;
		final int[] vertices;
		final boolean[] empty;
		final Cube[][] cubes;

		Flat(ModelPart root) {
			List<ModelPart> list = new ArrayList<>();
			List<Integer> ends = new ArrayList<>();
			add(root, list, ends);
			int n = list.size();
			parts = list.toArray(new ModelPart[0]);
			end = new int[n];
			vertices = new int[n];
			empty = new boolean[n];
			cubes = new Cube[n][];
			for (int i = 0; i < n; i++) {
				ModelPartAccessor acc = (ModelPartAccessor) (Object) parts[i];
				end[i] = ends.get(i);
				List<ModelPart.Cuboid> source = acc.zakoopt$cubes();
				cubes[i] = new Cube[source.size()];
				for (int c = 0; c < cubes[i].length; c++) {
					cubes[i][c] = new Cube(source.get(c));
					vertices[i] += cubes[i][c].index.length;
				}
			}
			// Preorder makes each subtree a contiguous range, including nested empty groups.
			for (int i = n - 1; i >= 0; i--) {
				empty[i] = vertices[i] == 0;
				for (int child = i + 1; empty[i] && child < end[i]; child = end[child]) {
					empty[i] = empty[child];
				}
			}
			parts[0] = null;
		}

		private void add(ModelPart part, List<ModelPart> list, List<Integer> ends) {
			int at = list.size();
			list.add(part);
			ends.add(0);
			for (ModelPart child : ((ModelPartAccessor) (Object) part).zakoopt$children().values()) {
				add(child, list, ends);
			}
			ends.set(at, list.size());
		}
	}
}
