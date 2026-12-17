package wtf.wyvern.utility.neuro;

import ai.djl.ndarray.NDArray;
import ai.djl.ndarray.NDList;
import ai.djl.ndarray.NDManager;
import ai.djl.ndarray.types.DataType;
import ai.djl.ndarray.types.Shape;
import ai.djl.nn.AbstractBlock;
import ai.djl.nn.Activation;
import ai.djl.nn.core.Linear;
import ai.djl.nn.recurrent.GRU;
import ai.djl.nn.recurrent.GRU.Builder;
import ai.djl.training.ParameterStore;
import ai.djl.util.PairList;

public final class GruBlock extends AbstractBlock {
   public static final int INT_CONST = 16;
   public static final int INT_CONST2 = 96;
   public static final int INT_CONST3 = 64;
   public static final int INT_CONST4 = 5;
   private final GRU gruField = ((Builder)((Builder)((Builder)((Builder)((Builder)GRU.builder().setStateSize(96)).setNumLayers(1)).optBatchFirst(true))
            .optReturnState(false))
         .optDropRate(0.1F))
      .build();
   private final Linear linearField = Linear.builder().setUnits(64L).build();
   private final Linear linearField2 = Linear.builder().setUnits(5L).build();

   public GruBlock() {
      super((byte)1);
      this.addChildBlock("gru", this.gruField);
      this.addChildBlock("first", this.linearField);
      this.addChildBlock("second", this.linearField2);
   }

   protected NDList forwardInternal(ParameterStore parameterStore, NDList nDList, boolean flag, PairList<String, Object> pairList) {
      NDArray nDArray = nDList.head();
      NDArray nDArray2 = this.gruField.forward(parameterStore, new NDList(new NDArray[]{nDArray}), flag).singletonOrThrow();
      Shape shape = nDArray2.getShape();
      long l = shape.get(0);
      long l2 = shape.get(1);
      NDArray nDArray3 = nDArray2.reshape(new long[]{l * l2, 96L});
      NDArray nDArray4 = this.linearField.forward(parameterStore, new NDList(new NDArray[]{nDArray3}), flag).singletonOrThrow();
      NDArray nDArray5 = this.linearField2.forward(parameterStore, new NDList(new NDArray[]{Activation.relu(nDArray4)}), flag).singletonOrThrow();
      return new NDList(new NDArray[]{nDArray5});
   }

   protected void initializeChildBlocks(NDManager nDManager, DataType dataType, Shape... value) {
      Shape shape = value[0];
      this.gruField.initialize(nDManager, dataType, new Shape[]{shape});
      Shape[] shapes = this.gruField.getOutputShapes(new Shape[]{shape});
      Shape shape2 = shapes[0];
      Shape shape3 = new Shape(new long[]{shape2.get(0) * shape2.get(1), 96L});
      this.linearField.initialize(nDManager, dataType, new Shape[]{shape3});
      Shape[] shapes2 = this.linearField.getOutputShapes(new Shape[]{shape3});
      this.linearField2.initialize(nDManager, dataType, new Shape[]{shapes2[0]});
   }

   public Shape[] getOutputShapes(Shape[] shapes) {
      Shape shape = shapes[0];
      return new Shape[]{new Shape(new long[]{shape.get(0) * shape.get(1), 5L})};
   }
}
