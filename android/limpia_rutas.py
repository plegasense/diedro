#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) Plegasense
"""Privacidad: sustituye (misma longitud) el nombre de usuario del equipo de compilación que quedó dentro de
binarios (rutas __FILE__ de OpenCASCADE, rutas de Dart) para que el APK no lo contenga.
Uso: python3 -I android/limpia_rutas.py <usuario> <archivo.a|.so|.aar> ...   (el .aar se reempaqueta)"""
import sys, zipfile, shutil, os
user = sys.argv[1].encode(); new = (b"builduser00000000"[:len(user)]).ljust(len(user), b"0")
# también la estructura de carpetas del proyecto (misma longitud)
ROOT = b"/Documents/Aplicaciones"; ROOT_NEW = b"/src/" + b"0" * (len(ROOT) - 5)
def scrub(b): return b.replace(user, new).replace(ROOT, ROOT_NEW)
for p in sys.argv[2:]:
    if p.endswith(".aar"):
        tmp = p + ".tmp"; n = 0
        with zipfile.ZipFile(p) as zi, zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as zo:
            for i in zi.infolist():
                d = zi.read(i.filename)
                if user in d or ROOT in d: n += d.count(user) + d.count(ROOT); d = scrub(d)
                zo.writestr(i, d)
        shutil.move(tmp, p); print(p, n)
    else:
        d = open(p, "rb").read()
        if user in d or ROOT in d: open(p, "wb").write(scrub(d)); print(p, d.count(user) + d.count(ROOT))
