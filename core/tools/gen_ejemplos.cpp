// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) Plegasense
// Genera los tres ejemplos que lleva la app (diseño propio de Diedro, GPL-3.0-or-later como el resto).
// Uso (desde la raíz del repo; OCCT = instalación de OCCT para el Mac):
//   clang++ -std=c++17 core/tools/gen_ejemplos.cpp -I$OCCT/include/opencascade -L$OCCT/lib -Wl,-rpath,$OCCT/lib \
//     -lTKDESTEP -lTKXCAF -lTKLCAF -lTKCDF -lTKXSBase -lTKPrim -lTKBO -lTKTopAlgo -lTKGeomBase -lTKBRep -lTKG3d -lTKG2d -lTKMath -lTKernel -o /tmp/gen_ejemplos
//   /tmp/gen_ejemplos android/app/src/main/assets/ejemplos
#include <BRepAlgoAPI_Cut.hxx>
#include <BRepBuilderAPI_MakeEdge.hxx>
#include <BRepBuilderAPI_MakeFace.hxx>
#include <BRepBuilderAPI_MakePolygon.hxx>
#include <BRepBuilderAPI_MakeWire.hxx>
#include <BRepPrimAPI_MakeBox.hxx>
#include <BRepPrimAPI_MakeCylinder.hxx>
#include <BRepPrimAPI_MakePrism.hxx>
#include <BRepPrimAPI_MakeRevol.hxx>
#include <GC_MakeArcOfCircle.hxx>
#include <STEPCAFControl_Writer.hxx>
#include <TDataStd_Name.hxx>
#include <TDocStd_Document.hxx>
#include <TopLoc_Location.hxx>
#include <XCAFDoc_DocumentTool.hxx>
#include <XCAFDoc_ShapeTool.hxx>
#include <gp_Ax2.hxx>
#include <cstdio>
#include <string>
#include <utility>
#include <vector>

static TopoDS_Shape cyl(gp_Pnt p, gp_Dir d, double r, double h) { return BRepPrimAPI_MakeCylinder(gp_Ax2(p, d), r, h).Shape(); }
static TopoDS_Shape box(double x, double y, double z, double dx, double dy, double dz) { return BRepPrimAPI_MakeBox(gp_Pnt(x, y, z), dx, dy, dz).Shape(); }
static TopoDS_Shape cut(const TopoDS_Shape& a, const TopoDS_Shape& b) { return BRepAlgoAPI_Cut(a, b).Shape(); }

// Eje escalonado: Ø20×25, Ø30×45, Ø24×30, Ø16×22; chaflanes 1×45° en los extremos.
static TopoDS_Shape eje() {
    const double rz[][2] = {{0, 0}, {9, 0}, {10, 1}, {10, 25}, {15, 25}, {15, 70}, {12, 70}, {12, 100}, {8, 100}, {8, 121}, {7, 122}, {0, 122}};
    BRepBuilderAPI_MakePolygon p;
    for (auto& v : rz) p.Add(gp_Pnt(v[1], 0, v[0]));
    p.Close();
    return BRepPrimAPI_MakeRevol(BRepBuilderAPI_MakeFace(p.Wire()).Face(), gp_Ax1(gp_Pnt(0, 0, 0), gp_Dir(1, 0, 0))).Shape();
}

// Escuadra: base 80×60×10 con 4 taladros Ø9, pared 80×10×50 con 2 taladros Ø11 y redondeo interior R6.
static TopoDS_Shape escuadra() {
    gp_Pnt a(0, 0, 0), b(0, 60, 0), c(0, 60, 60), d(0, 50, 60), e(0, 50, 16), m(0, 48.2426, 11.7574), f(0, 44, 10), g(0, 0, 10);
    BRepBuilderAPI_MakeWire w;
    auto L = [&](gp_Pnt p, gp_Pnt q) { w.Add(BRepBuilderAPI_MakeEdge(p, q).Edge()); };
    L(a, b); L(b, c); L(c, d); L(d, e);
    w.Add(BRepBuilderAPI_MakeEdge(GC_MakeArcOfCircle(e, m, f).Value()).Edge());
    L(f, g); L(g, a);
    TopoDS_Shape s = BRepPrimAPI_MakePrism(BRepBuilderAPI_MakeFace(w.Wire()).Face(), gp_Vec(80, 0, 0)).Shape();
    for (double x : {12., 68.}) for (double y : {10., 34.}) s = cut(s, cyl(gp_Pnt(x, y, -1), gp::DZ(), 4.5, 12));
    for (double x : {20., 60.}) s = cut(s, cyl(gp_Pnt(x, 49, 38), gp::DY(), 5.5, 12));
    return s;
}

static TopoDS_Shape base() {
    TopoDS_Shape s = box(0, 0, 0, 140, 50, 10);
    for (double x : {8., 132.}) for (double y : {10., 40.}) s = cut(s, cyl(gp_Pnt(x, y, -1), gp::DZ(), 3.3, 12));
    return s;
}
static TopoDS_Shape soporte() { return cut(box(0, 0, 0, 18, 50, 40), cyl(gp_Pnt(-1, 25, 24), gp::DX(), 11, 20)); }
static TopoDS_Shape arbol() { return cyl(gp_Pnt(0, 0, 0), gp::DX(), 10, 150); }

static void escribe(const std::string& path, const Handle(TDocStd_Document)& doc) {
    STEPCAFControl_Writer w;
    w.SetNameMode(true);
    if (!w.Transfer(doc, STEPControl_AsIs) || w.Write(path.c_str()) != IFSelect_RetDone) fprintf(stderr, "fallo %s\n", path.c_str());
}
static TDF_Label parte(const Handle(XCAFDoc_ShapeTool)& st, const TopoDS_Shape& s, const char* n) {
    TDF_Label l = st->AddShape(s, Standard_False);
    TDataStd_Name::Set(l, n);
    return l;
}
static void pieza(const std::string& path, const TopoDS_Shape& s, const char* n) {
    Handle(TDocStd_Document) doc = new TDocStd_Document("XCAF");
    parte(XCAFDoc_DocumentTool::ShapeTool(doc->Main()), s, n);
    escribe(path, doc);
}

int main(int argc, char** argv) {
    std::string dir = argc > 1 ? argv[1] : ".";
    pieza(dir + "/eje.step", eje(), "EJ_PIEZA");
    pieza(dir + "/escuadra.step", escuadra(), "EJ_PIEZA");
    // Conjunto: base, dos soportes iguales y un eje. La app traduce los nombres EJ_* al copiar el ejemplo.
    Handle(TDocStd_Document) doc = new TDocStd_Document("XCAF");
    Handle(XCAFDoc_ShapeTool) st = XCAFDoc_DocumentTool::ShapeTool(doc->Main());
    TDF_Label root = st->NewShape();
    TDataStd_Name::Set(root, "EJ_CONJUNTO");
    TDF_Label lb = parte(st, base(), "EJ_BASE"), ls = parte(st, soporte(), "EJ_SOPORTE"), le = parte(st, arbol(), "EJ_EJE");
    auto pon = [&](const TDF_Label& l, double x, double y, double z) {
        gp_Trsf t; t.SetTranslation(gp_Vec(x, y, z));
        // Nombre «NAUO» = genérico: el visor enseña el de la pieza. Sin nombre salía «=>[0:1:1:4]».
        TDataStd_Name::Set(st->AddComponent(root, l, TopLoc_Location(t)), "NAUO");
    };
    pon(lb, 0, 0, 0);
    pon(ls, 20, 0, 10);
    pon(ls, 102, 0, 10);
    pon(le, -5, 25, 34);
    st->UpdateAssemblies();
    escribe(dir + "/conjunto.step", doc);
    return 0;
}
