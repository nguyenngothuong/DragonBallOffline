"""Chèn apk_overlay/ vào APK dùng làm nguồn ảnh (chỉ để đóng gói JAR, iOS, Mac, Windows; APK này không cài được nữa)."""
import os
import sys
import zipfile

apk = sys.argv[1]
root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "apk_overlay")
new = {}
for d, _, files in os.walk(root):
    for f in files:
        p = os.path.join(d, f)
        name = os.path.relpath(p, root).replace(os.sep, "/")
        if name != "AndroidManifest.xml":
            new[name] = p
with zipfile.ZipFile(apk) as a, zipfile.ZipFile(apk + ".tmp", "w", zipfile.ZIP_STORED) as b:
    for i in a.infolist():
        if i.filename not in new:
            b.writestr(i.filename, a.read(i))
    for name in sorted(new):
        b.write(new[name], name)
os.replace(apk + ".tmp", apk)
print(len(new), "file chen vao", os.path.basename(apk))
