package ru.recoin.implement.features.modules.render.cosmetics.loader;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import ru.recoin.implement.features.modules.render.cosmetics.model.CosmeticModel;
import ru.recoin.implement.features.modules.render.cosmetics.model.ModelPosition;

public class CosmeticLoader {
   private static CosmeticLoader instance;
   private final Map<Integer, CosmeticModel> loadedCosmetics = new ConcurrentHashMap<>();
   private final Map<String, Identifier> textureCache = new ConcurrentHashMap<>();

   public static CosmeticLoader getInstance() {
      if (instance == null) {
         instance = new CosmeticLoader();
      }
      return instance;
   }

   public CosmeticModel loadFromResource(String path) {
      try (InputStream in = CosmeticLoader.class.getResourceAsStream(path)) {
         if (in == null) return null;
         String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
         return this.loadFromJson(json);
      } catch (Exception e) {
         return null;
      }
   }

   public CosmeticModel loadFromJson(String json) {
      try {
         JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
         return this.loadFromJson(obj);
      } catch (Exception e) {
         return null;
      }
   }

   public CosmeticModel loadFromJson(JsonObject obj) {
      try {
         if (obj.has("name") && obj.has("model")) {
            String name = obj.get("name").getAsString();
            int id = obj.has("id") ? obj.get("id").getAsInt() : name.hashCode();
            int category = obj.has("category") ? obj.get("category").getAsInt() : 1;
            CosmeticModel model = new CosmeticModel(name, id, category);
            JsonObject modelObj = obj.getAsJsonObject("model");
            model.setRawModelJson(modelObj.toString());

            if (obj.has("texture")) {
               String b64 = obj.get("texture").getAsString();
               Identifier texId = this.loadTextureFromBase64(name, id, b64);
               model.setTextureId(texId);
            }

            this.parseModelPosition(obj, model);
            if (obj.has("height")) {
               model.setHeight(obj.get("height").getAsFloat());
            }
            if (obj.has("scale")) {
               model.setScale(obj.get("scale").getAsFloat());
            }
            if (obj.has("previewScale")) {
               model.setPreviewScale(obj.get("previewScale").getAsFloat());
            }
            if (obj.has("previewY")) {
               model.setPreviewY(obj.get("previewY").getAsFloat());
            }
            if (obj.has("animation")) {
               model.setAnimationJson(obj.getAsJsonObject("animation"));
            }

            this.loadedCosmetics.put(id, model);
            return model;
         }
      } catch (Exception ignored) {}
      return null;
   }

   private void parseModelPosition(JsonObject obj, CosmeticModel model) {
      if (obj.has("pos")) {
         model.setPosition(ModelPosition.getById(obj.get("pos").getAsInt()));
      }
      if (obj.has("scale")) {
         model.setScale(obj.get("scale").getAsFloat());
      }
      if (obj.has("x")) {
         model.setX(obj.get("x").getAsFloat());
      }
      if (obj.has("y")) {
         model.setY(obj.get("y").getAsFloat());
      }
      if (obj.has("z")) {
         model.setZ(obj.get("z").getAsFloat());
      }
      if (obj.has("yaw")) {
         model.setYaw(obj.get("yaw").getAsFloat());
      }
      if (obj.has("pitch")) {
         model.setPitch(obj.get("pitch").getAsFloat());
      }
      if (obj.has("roll")) {
         model.setRoll(obj.get("roll").getAsFloat());
      }
   }

   private Identifier loadTextureFromBase64(String name, int id, String base64) {
      try {
         String key = name.replace(" ", "").toLowerCase() + "_" + id;
         if (this.textureCache.containsKey(key)) {
            return this.textureCache.get(key);
         }

         byte[] bytes = Base64.getDecoder().decode(base64);
         NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes));
         Identifier texId = Identifier.of("recoin", "cosmetic/" + key);
         Runnable registerTask = () -> {
            NativeImageBackedTexture texture = new NativeImageBackedTexture(() -> "recoin cosmetic", image);
            MinecraftClient.getInstance().getTextureManager().registerTexture(texId, texture);
            this.textureCache.put(key, texId);
         };

         if (MinecraftClient.getInstance().isOnThread()) {
            registerTask.run();
         } else {
            MinecraftClient.getInstance().execute(registerTask);
         }

         this.textureCache.put(key, texId);
         return texId;
      } catch (Exception e) {
         return null;
      }
   }

   public CosmeticModel getCosmetic(int id) {
      return this.loadedCosmetics.get(id);
   }

   public Map<Integer, CosmeticModel> getAllCosmetics() {
      return this.loadedCosmetics;
   }
}
