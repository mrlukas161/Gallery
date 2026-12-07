import sys, os, numpy as np
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), "results"); vis, crops = sys.argv[1], sys.argv[2]
np.save(os.path.join(R, f"vec_{vis}_coco1k_{crops}.npy"), np.load(os.path.join(R, f"vec_{vis}_coco_{crops}.npy"))[:1000]); print("ok")
