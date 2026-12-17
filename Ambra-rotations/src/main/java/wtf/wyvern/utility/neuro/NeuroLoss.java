package wtf.wyvern.utility.neuro;

import ai.djl.ndarray.NDArray;
import ai.djl.ndarray.NDList;
import ai.djl.training.loss.Loss;

public final class NeuroLoss extends Loss {
   public NeuroLoss() {
      super("NeuroV2Loss");
   }

   public NDArray evaluate(NDList nDList, NDList nDList2) {
      NDArray nDArray = nDList.singletonOrThrow();
      NDArray nDArray2 = nDList2.singletonOrThrow();
      NDArray nDArray3 = nDArray.get(":,2", new Object[0]);
      NDArray nDArray4 = nDArray3.reshape(new long[]{-1L, 1L});
      NDArray nDArray5 = nDArray.get(":,0:2", new Object[0]);
      NDArray nDArray6 = nDArray2.get(":,0:2", new Object[0]).sub(nDArray5).square().mean(new int[]{1}, true);
      NDArray nDArray7 = nDArray5.abs().mean(new int[]{1}, true);
      NDArray nDArray8 = nDArray4.mul(2.0F).add(1.0F).add(nDArray7.mul(0.1F)).minimum(4.0F);
      NDArray nDArray9 = nDArray6.mul(nDArray8).sum().div(nDArray8.sum());
      NDArray nDArray10 = nDArray2.get(":,2", new Object[0]);
      NDArray nDArray11 = nDArray10.maximum(0.0F).sub(nDArray10.mul(nDArray3)).add(nDArray10.abs().neg().exp().add(1.0F).log()).mean();
      NDArray nDArray12 = nDArray2.get(":,3:5", new Object[0]).sub(nDArray.get(":,3:5", new Object[0])).square().mean(new int[]{1}, true);
      NDArray nDArray13 = nDArray12.mul(nDArray4).sum().div(nDArray4.sum().add(1.0E-6F));
      return nDArray9.add(nDArray11.mul(0.5F)).add(nDArray13.mul(0.5F));
   }
}
