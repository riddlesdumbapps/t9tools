"""Makes a voice about half the size without changing how it sounds: the big tables of numbers are kept at 16 bits
and turned back into 32 when the voice is loaded, so it runs exactly as fast as before.
Needs: pip install onnx numpy.  python3 halve.py in.onnx out.onnx"""
import sys
import numpy as np
import onnx
from onnx import TensorProto, helper, numpy_helper

m = onnx.load(sys.argv[1]); g = m.graph; casts = []; keep = []
for t in g.initializer:
    a = numpy_helper.to_array(t)
    if t.data_type != TensorProto.FLOAT or a.size < 256 or np.abs(a).max() > 65000: keep.append(t); continue
    keep.append(numpy_helper.from_array(a.astype(np.float16), t.name + "_half"))
    casts.append(helper.make_node("Cast", [t.name + "_half"], [t.name], name=t.name + "_whole", to=TensorProto.FLOAT))
nodes = list(g.node); del g.node[:]; g.node.extend(casts + nodes); del g.initializer[:]; g.initializer.extend(keep)
one = {p.key: p.value for p in m.metadata_props}; del m.metadata_props[:]; helper.set_model_props(m, one)      # some voices list a detail twice
onnx.checker.check_model(m); onnx.save(m, sys.argv[2]); print(len(casts), "tables halved")
