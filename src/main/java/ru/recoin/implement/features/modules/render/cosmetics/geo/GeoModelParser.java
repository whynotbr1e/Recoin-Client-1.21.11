package ru.recoin.implement.features.modules.render.cosmetics.geo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;

public class GeoModelParser {
   public static GeoModel parse(String jsonStr) {
      try {
         JsonObject json = JsonParser.parseString(jsonStr).getAsJsonObject();
         return parseModel(json);
      } catch (Exception e) {
         return null;
      }
   }

   private static GeoModel parseModel(JsonObject root) {
      JsonArray geometryArray = root.getAsJsonArray("minecraft:geometry");
      if (geometryArray != null && !geometryArray.isEmpty()) {
         JsonObject geom = geometryArray.get(0).getAsJsonObject();
         JsonObject desc = geom.getAsJsonObject("description");
         int texWidth = desc.has("texture_width") ? desc.get("texture_width").getAsInt() : 64;
         int texHeight = desc.has("texture_height") ? desc.get("texture_height").getAsInt() : 64;
         GeoModel model = new GeoModel();
         model.textureWidth = texWidth;
         model.textureHeight = texHeight;
         JsonArray bonesArray = geom.getAsJsonArray("bones");
         if (bonesArray != null) {
            HashMap<String, GeoBone> boneMap = new HashMap<>();

            for (JsonElement elem : bonesArray) {
               JsonObject boneJson = elem.getAsJsonObject();
               GeoBone bone = parseBone(boneJson, texWidth, texHeight);
               boneMap.put(bone.name, bone);
            }

            for (JsonElement elem : bonesArray) {
               JsonObject boneJson = elem.getAsJsonObject();
               String name = boneJson.get("name").getAsString();
               GeoBone bone = boneMap.get(name);
               if (boneJson.has("parent")) {
                  String parentName = boneJson.get("parent").getAsString();
                  GeoBone parent = boneMap.get(parentName);
                  if (parent != null) {
                     parent.childBones.add(bone);
                     bone.parent = parent;
                  }
               } else {
                  model.topLevelBones.add(bone);
               }
            }
         }

         return model;
      } else {
         return null;
      }
   }

   private static GeoBone parseBone(JsonObject boneJson, int texWidth, int texHeight) {
      String name = boneJson.get("name").getAsString();
      GeoBone bone = new GeoBone(name);
      if (boneJson.has("pivot")) {
         JsonArray pivot = boneJson.getAsJsonArray("pivot");
         bone.rotationPointX = -pivot.get(0).getAsFloat();
         bone.rotationPointY = pivot.get(1).getAsFloat();
         bone.rotationPointZ = pivot.get(2).getAsFloat();
      }

      if (boneJson.has("rotation")) {
         JsonArray rot = boneJson.getAsJsonArray("rotation");
         bone.setRotationX((float) Math.toRadians(-rot.get(0).getAsFloat()));
         bone.setRotationY((float) Math.toRadians(-rot.get(1).getAsFloat()));
         bone.setRotationZ((float) Math.toRadians(rot.get(2).getAsFloat()));
      }

      if (boneJson.has("cubes")) {
         for (JsonElement cubeElem : boneJson.getAsJsonArray("cubes")) {
            JsonObject cubeJson = cubeElem.getAsJsonObject();
            GeoCube cube = parseCube(cubeJson, texWidth, texHeight);
            bone.childCubes.add(cube);
         }
      }

      return bone;
   }

   public static GeoCube parseCube(JsonObject cubeJson, int texWidth, int texHeight) {
      float[] origin = parseFloatArray(cubeJson, "origin", new float[]{0.0F, 0.0F, 0.0F});
      float[] size = parseFloatArray(cubeJson, "size", new float[]{1.0F, 1.0F, 1.0F});
      float[] pivot = parseFloatArray(cubeJson, "pivot", (float[]) origin.clone());
      float[] rotation = parseFloatArray(cubeJson, "rotation", new float[]{0.0F, 0.0F, 0.0F});
      float inflate = cubeJson.has("inflate") ? cubeJson.get("inflate").getAsFloat() : 0.0F;
      boolean mirror = cubeJson.has("mirror") && cubeJson.get("mirror").getAsBoolean();
      GeoCube cube = new GeoCube(size[0], size[1], size[2]);
      cube.pivot = new Vec3F(-pivot[0], pivot[1], pivot[2]);
      cube.rotation = new Vec3F((float) Math.toRadians(-rotation[0]), (float) Math.toRadians(-rotation[1]), (float) Math.toRadians(rotation[2]));
      cube.inflate = inflate;
      cube.mirror = mirror;
      buildCubeQuads(cube, origin, size, inflate, mirror, cubeJson, texWidth, texHeight);
      return cube;
   }

   private static void buildCubeQuads(GeoCube cube, float[] origin, float[] size, float inflate, boolean mirror, JsonObject cubeJson, int texWidth, int texHeight) {
      float ox = origin[0] - inflate;
      float oy = origin[1] - inflate;
      float oz = origin[2] - inflate;
      float sx = size[0] + inflate * 2.0F;
      float sy = size[1] + inflate * 2.0F;
      float sz = size[2] + inflate * 2.0F;
      float u = 0.0F;
      float v = 0.0F;
      boolean perFace = false;
      JsonObject faces = null;
      if (cubeJson.has("uv")) {
         JsonElement uvElem = cubeJson.get("uv");
         if (uvElem.isJsonArray()) {
            JsonArray uvArr = uvElem.getAsJsonArray();
            u = uvArr.get(0).getAsFloat();
            v = uvArr.get(1).getAsFloat();
         } else if (uvElem.isJsonObject()) {
            perFace = true;
            faces = uvElem.getAsJsonObject();
         }
      }

      float minX = -(ox + sx) / 16.0F;
      float minY = oy / 16.0F;
      float minZ = oz / 16.0F;
      float maxX = -ox / 16.0F;
      float maxY = (oy + sy) / 16.0F;
      float maxZ = (oz + sz) / 16.0F;
      if (perFace && faces != null) {
         cube.quads[0] = buildQuadPerFace(faces, "west", minX, minY, minZ, minX, maxY, maxZ, -1.0F, 0.0F, 0.0F, texWidth, texHeight);
         cube.quads[1] = buildQuadPerFace(faces, "east", maxX, minY, minZ, maxX, maxY, maxZ, 1.0F, 0.0F, 0.0F, texWidth, texHeight);
         cube.quads[2] = buildQuadPerFace(faces, "down", minX, minY, minZ, maxX, minY, maxZ, 0.0F, -1.0F, 0.0F, texWidth, texHeight);
         cube.quads[3] = buildQuadPerFace(faces, "up", minX, maxY, minZ, maxX, maxY, maxZ, 0.0F, 1.0F, 0.0F, texWidth, texHeight);
         cube.quads[4] = buildQuadPerFace(faces, "north", minX, minY, minZ, maxX, maxY, minZ, 0.0F, 0.0F, -1.0F, texWidth, texHeight);
         cube.quads[5] = buildQuadPerFace(faces, "south", minX, minY, maxZ, maxX, maxY, maxZ, 0.0F, 0.0F, 1.0F, texWidth, texHeight);
      } else {
         cube.quads[0] = buildQuadBox(minX, minY, minZ, minX, maxY, maxZ, -1.0F, 0.0F, 0.0F, u, v, sz, sy, sx, texWidth, texHeight, "west");
         cube.quads[1] = buildQuadBox(maxX, minY, minZ, maxX, maxY, maxZ, 1.0F, 0.0F, 0.0F, u, v, sz, sy, sx, texWidth, texHeight, "east");
         cube.quads[2] = buildQuadBox(minX, minY, minZ, maxX, minY, maxZ, 0.0F, -1.0F, 0.0F, u, v, sz, sy, sx, texWidth, texHeight, "down");
         cube.quads[3] = buildQuadBox(minX, maxY, minZ, maxX, maxY, maxZ, 0.0F, 1.0F, 0.0F, u, v, sz, sy, sx, texWidth, texHeight, "up");
         cube.quads[4] = buildQuadBox(minX, minY, minZ, maxX, maxY, minZ, 0.0F, 0.0F, -1.0F, u, v, sz, sy, sx, texWidth, texHeight, "north");
         cube.quads[5] = buildQuadBox(minX, minY, maxZ, maxX, maxY, maxZ, 0.0F, 0.0F, 1.0F, u, v, sz, sy, sx, texWidth, texHeight, "south");
      }
   }

   private static GeoQuad buildQuadPerFace(JsonObject faces, String face, float x1, float y1, float z1, float x2, float y2, float z2, float nx, float ny, float nz, int tw, int th) {
      if (!faces.has(face)) {
         return null;
      }

      JsonObject faceObj = faces.getAsJsonObject(face);
      JsonArray uv = faceObj.getAsJsonArray("uv");
      JsonArray uvSize = faceObj.getAsJsonArray("uv_size");
      float u = uv.get(0).getAsFloat() / tw;
      float v = uv.get(1).getAsFloat() / th;
      float us = uvSize.get(0).getAsFloat() / tw;
      float vs = uvSize.get(1).getAsFloat() / th;
      GeoVertex[] vertices = buildFaceVertices(face, x1, y1, z1, x2, y2, z2, u, v, us, vs);
      return new GeoQuad(vertices, nx, ny, nz);
   }

   private static GeoQuad buildQuadBox(float x1, float y1, float z1, float x2, float y2, float z2, float nx, float ny, float nz, float u, float v, float sz, float sy, float sx, float tw, float th, String face) {
      float fu;
      float fv;
      float fus;
      float fvs;
      switch (face) {
         case "north":
            fu = (u + sz + sx) / tw;
            fv = (v + sz) / th;
            fus = sx / tw;
            fvs = sy / th;
            break;
         case "south":
            fu = (u + sz + sx + sz) / tw;
            fv = (v + sz) / th;
            fus = sx / tw;
            fvs = sy / th;
            break;
         case "east":
            fu = u / tw;
            fv = (v + sz) / th;
            fus = sz / tw;
            fvs = sy / th;
            break;
         case "west":
            fu = (u + sz + sx) / tw;
            fv = (v + sz) / th;
            fus = sz / tw;
            fvs = sy / th;
            break;
         case "up":
            fu = (u + sz) / tw;
            fv = v / th;
            fus = sx / tw;
            fvs = sz / th;
            break;
         case "down":
            fu = (u + sz + sx) / tw;
            fv = v / th;
            fus = sx / tw;
            fvs = sz / th;
            break;
         default:
            fu = 0.0F;
            fv = 0.0F;
            fus = 0.0F;
            fvs = 0.0F;
      }

      GeoVertex[] vertices = buildFaceVertices(face, x1, y1, z1, x2, y2, z2, fu, fv, fus, fvs);
      return new GeoQuad(vertices, nx, ny, nz);
   }

   private static GeoVertex[] buildFaceVertices(String face, float x1, float y1, float z1, float x2, float y2, float z2, float u, float v, float us, float vs) {
      GeoVertex[] vertices = new GeoVertex[4];
      float u2 = u + us;
      float v2 = v + vs;
      switch (face) {
         case "north":
            vertices[0] = new GeoVertex(x2, y2, z1, u, v);
            vertices[1] = new GeoVertex(x1, y2, z1, u2, v);
            vertices[2] = new GeoVertex(x1, y1, z1, u2, v2);
            vertices[3] = new GeoVertex(x2, y1, z1, u, v2);
            break;
         case "south":
            vertices[0] = new GeoVertex(x1, y2, z2, u, v);
            vertices[1] = new GeoVertex(x2, y2, z2, u2, v);
            vertices[2] = new GeoVertex(x2, y1, z2, u2, v2);
            vertices[3] = new GeoVertex(x1, y1, z2, u, v2);
            break;
         case "east":
            vertices[0] = new GeoVertex(x2, y2, z2, u, v);
            vertices[1] = new GeoVertex(x2, y2, z1, u2, v);
            vertices[2] = new GeoVertex(x2, y1, z1, u2, v2);
            vertices[3] = new GeoVertex(x2, y1, z2, u, v2);
            break;
         case "west":
            vertices[0] = new GeoVertex(x1, y2, z1, u, v);
            vertices[1] = new GeoVertex(x1, y2, z2, u2, v);
            vertices[2] = new GeoVertex(x1, y1, z2, u2, v2);
            vertices[3] = new GeoVertex(x1, y1, z1, u, v2);
            break;
         case "up":
            vertices[0] = new GeoVertex(x1, y2, z1, u, v);
            vertices[1] = new GeoVertex(x1, y2, z2, u, v2);
            vertices[2] = new GeoVertex(x2, y2, z2, u2, v2);
            vertices[3] = new GeoVertex(x2, y2, z1, u2, v);
            break;
         case "down":
            vertices[0] = new GeoVertex(x2, y1, z1, u, v);
            vertices[1] = new GeoVertex(x2, y1, z2, u, v2);
            vertices[2] = new GeoVertex(x1, y1, z2, u2, v2);
            vertices[3] = new GeoVertex(x1, y1, z1, u2, v);
            break;
      }

      return vertices;
   }

   private static float[] parseFloatArray(JsonObject obj, String name, float[] def) {
      if (!obj.has(name)) {
         return def;
      }

      JsonArray arr = obj.getAsJsonArray(name);
      float[] result = new float[arr.size()];
      for (int i = 0; i < arr.size(); i++) {
         result[i] = arr.get(i).getAsFloat();
      }
      return result;
   }
}
