# Abre a animacao Oni articulada com mais tchan e deixa o viewport pronto.
import runpy
from pathlib import Path

import bpy

SCRIPT = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
runpy.run_path(str(SCRIPT), run_name="__main__")
bpy.context.scene.frame_set(1)
print("ONI_TCHAN_OPEN", SCRIPT)
