#!/usr/bin/env python3
"""Arma manifiesto.json: mods de Modrinth + archivos propios (rama 'descargas').

Uso: python3 herramientas/manifiesto.py <carpeta_descargas> <url_base_descargas> [salida]
  carpeta_descargas: copia local de lo que hay en la rama 'descargas' (mod, launcher.jar, videos…)
"""
import hashlib, json, os, sys, urllib.request

MODRINTH = {   # slug: versión exacta para 1.21.11
    "fabric-api": "0.141.7", "sodium": "0.8.15-beta.2", "lithium": "0.21.4",
    "ferrite-core": "8.2.0", "iris": "1.10.8", "logical-zoom": "0.0.34",
}
# archivo de la rama descargas -> destino dentro de la carpeta del juego
PROPIOS = {"premiosalexitos-mod.jar": "mods/premiosalexitos-mod.jar"}


def sha1(p):
    h = hashlib.sha1()
    with open(p, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b""):
            h.update(b)
    return h.hexdigest()


def modrinth(slug, ver):
    url = f"https://api.modrinth.com/v2/project/{slug}/version?game_versions=%5B%221.21.11%22%5D&loaders=%5B%22fabric%22%5D"
    req = urllib.request.Request(url, headers={"User-Agent": "premios-alexitos-launcher"})
    for v in json.load(urllib.request.urlopen(req)):
        if ver in v["version_number"]:
            f = next((x for x in v["files"] if x["primary"]), v["files"][0])
            return {"destino": "mods/" + f["filename"], "url": f["url"], "sha1": f["hashes"]["sha1"], "tam": f["size"]}
    raise SystemExit(f"No encontré {slug} {ver}")


def main():
    carpeta, base = sys.argv[1], sys.argv[2].rstrip("/") + "/"
    salida = sys.argv[3] if len(sys.argv) > 3 else "manifiesto.json"
    archivos = [modrinth(s, v) for s, v in MODRINTH.items()]
    for nombre, destino in PROPIOS.items():
        p = os.path.join(carpeta, nombre)
        archivos.append({"destino": destino, "url": base + nombre, "sha1": sha1(p), "tam": os.path.getsize(p)})
    # videos y voces (7b/7c): todo lo que esté en videos/ y voces/
    for sub in ("videos", "voces"):
        d = os.path.join(carpeta, sub)
        if os.path.isdir(d):
            for n in sorted(os.listdir(d)):
                p = os.path.join(d, n)
                archivos.append({"destino": f"premios/{sub}/{n}", "url": f"{base}{sub}/{n}", "sha1": sha1(p), "tam": os.path.getsize(p)})
    m = {"archivos": archivos, "pack": ""}
    lj = os.path.join(carpeta, "launcher.jar")
    if os.path.exists(lj):
        ver = open(os.path.join(carpeta, "launcher.version")).read().strip()
        m["launcher"] = {"version": ver, "url": base + "launcher.jar", "sha1": sha1(lj), "tam": os.path.getsize(lj)}
    with open(salida, "w", encoding="utf-8") as f:
        json.dump(m, f, indent=2, ensure_ascii=False)
    print(f"{salida}: {len(archivos)} archivos")


if __name__ == "__main__":
    main()
