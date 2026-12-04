package ru.recoin.api.mods.zakoopt.block;

import lombok.experimental.UtilityClass;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@UtilityClass
public class SpawnerReplay {
	public final double DISTANCE = 6.0;
	private final Map<Object, Recording> CACHE = new IdentityHashMap<>();
	private long cachedTick = Long.MIN_VALUE;
	private final MatrixStack SCRATCH = new MatrixStack();

	private record Call(Method order, Object[] orderArgs, Method method, Object[] args, MatrixStack.Entry pose) {
	}

	private final class Recording {
		final List<Call> calls = new ArrayList<>();
		final double x, y, z;
		boolean replayable = true;

		Recording(Vec3d camera) {
			x = camera.x;
			y = camera.y;
			z = camera.z;
		}
	}

	public boolean replay(Object key, long tick, Vec3d camera, OrderedRenderCommandQueue collector) {
		if (tick != cachedTick) {
			CACHE.clear();
			cachedTick = tick;
		}
		Recording recording = CACHE.get(key);
		if (recording == null || !recording.replayable) {
			return false;
		}
		replay(recording, camera, collector);
		return true;
	}

	public double distanceSq(BlockPos pos, Vec3d camera) {
		double dx = pos.getX() + 0.5 - camera.x, dy = pos.getY() + 0.5 - camera.y, dz = pos.getZ() + 0.5 - camera.z;
		return dx * dx + dy * dy + dz * dz;
	}

	public void submit(Object key, long tick, Vec3d camera, OrderedRenderCommandQueue collector, Consumer<OrderedRenderCommandQueue> body) {
		if (tick != cachedTick) {
			CACHE.clear();
			cachedTick = tick;
		}
		Recording recording = CACHE.get(key);
		if (recording == null) {
			recording = new Recording(camera);
			CACHE.put(key, recording);
			body.accept((OrderedRenderCommandQueue) recorder(OrderedRenderCommandQueue.class, collector, recording, null, -1));
		} else if (!recording.replayable) {
			body.accept(collector);
		} else {
			replay(recording, camera, collector);
		}
	}

	private Object recorder(Class<?> type, Object target, Recording recording, Method order, int orderIndex) {
		return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
			if (method.getDeclaringClass() == Object.class) {
				return method.getName().equals("equals") ? proxy == args[0] : method.invoke(target, args);
			}
			Object result = invoke(method, target, args);
			if (method.getReturnType() == RenderCommandQueue.class && order == null) {
				return recorder(RenderCommandQueue.class, result, recording, method, (Integer) args[0]);
			}
			if (method.getReturnType() == void.class) {
				record(recording, order, orderIndex, method, args);
			} else {
				recording.replayable = false;
			}
			return result;
		});
	}

	private void record(Recording recording, Method order, int orderIndex, Method method, Object[] args) {
		Object[] stored = args == null ? null : args.clone();
		MatrixStack.Entry pose = null;
		for (int i = 0; stored != null && i < stored.length; i++) {
			if (stored[i] instanceof MatrixStack stack) {
				if (pose != null) {
					recording.replayable = false;
				}
				pose = stack.peek().copy();
				stored[i] = SCRATCH;
			}
		}
		recording.calls.add(new Call(order, order == null ? null : new Object[]{orderIndex}, method, stored, pose));
	}

	private void replay(Recording recording, Vec3d camera, OrderedRenderCommandQueue collector) {
		float dx = (float) (recording.x - camera.x), dy = (float) (recording.y - camera.y), dz = (float) (recording.z - camera.z);
		for (Call call : recording.calls) {
			if (call.pose != null) {
				SCRATCH.peek().copy(call.pose);
				SCRATCH.peek().getPositionMatrix().translateLocal(dx, dy, dz);
			}
			Object target = call.order == null ? collector : invoke(call.order, collector, call.orderArgs);
			invoke(call.method, target, call.args);
		}
	}

	private Object invoke(Method method, Object target, Object[] args) {
		try {
			return method.invoke(target, args);
		} catch (InvocationTargetException e) {
			throw e.getCause() instanceof RuntimeException r ? r : new RuntimeException(e.getCause());
		} catch (IllegalAccessException e) {
			throw new RuntimeException(e);
		}
	}
}
