import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
import cv2
import numpy as np

SCRIPT=Path(__file__).with_name("template_builder.py")

class TemplateBuilderTest(unittest.TestCase):
    def test_crop_and_inspect(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory)
            screenshot=root/"sample.png"
            image=np.zeros((100,200,3),dtype=np.uint8)
            image[10:30,20:60]=255
            cv2.imwrite(str(screenshot),image)
            subprocess.run([sys.executable,str(SCRIPT),"inspect",str(screenshot),"--output",str(root/"grid.png")],check=True,capture_output=True)
            subprocess.run([sys.executable,str(SCRIPT),"crop",str(screenshot),"--rect",".1",".1",".3",".3","--normalized","--name","rank_A","--output-dir",str(root)],check=True,capture_output=True)
            result=cv2.imread(str(root/"rank_A.png"))
            self.assertEqual(result.shape,(20,40,3))
            self.assertTrue(np.all(result==255))
            self.assertTrue((root/"grid.png").exists())
            invalid=subprocess.run([sys.executable,str(SCRIPT),"crop",str(screenshot),"--rect","0","0","999","999","--name","rank_A"],capture_output=True)
            self.assertNotEqual(invalid.returncode,0)

if __name__=="__main__":
    unittest.main()
