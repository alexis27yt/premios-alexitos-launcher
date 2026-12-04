#!/usr/bin/env python3
"""Arma manifiesto.json: mods de Modrinth + archivos propios (rama 'descargas').

Uso: python3 herramientas/manifiesto.py <carpeta_descargas> <url_base_descargas> [salida] [carpeta_videos]
  carpeta_descargas: copia local de la rama 'descargas' (mod, launcher.jar, ffmpeg.exe, videos/…)
  carpeta_videos: videos ya preparados (<id>.mp4, 720p). Se parten en piezas de 95 MB dentro de
                  carpeta_descargas/videos/ (GitHub no acepta archivos de más de 100 MB).
"""
import hashlib, json, os, sys, urllib.request

MODRINTH = {   # slug: versión exacta para 1.21.11
    "fabric-api": "0.141.7", "sodium": "0.8.15-beta.2", "lithium": "0.21.4",
    "ferrite-core": "8.2.0", "iris": "1.10.8", "logical-zoom": "0.0.34",
}
# archivo de la rama descargas -> (destino dentro de la carpeta del juego, sistema o None)
PROPIOS = {"premiosalexitos-mod.jar": ("mods/premiosalexitos-mod.jar", None),
           "ffmpeg.exe": ("premios/ffmpeg/ffmpeg.exe", "windows"),
           "piper_windows.zip": ("premios/piper.zip", "windows"),
           "vosk-modelo-es.zip": ("premios/vosk.zip", None)}
EXTRAER = {"piper_windows.zip": "premios/piper",    # zips que el launcher descomprime
           "vosk-modelo-es.zip": "premios/vosk"}
PIEZA = int(os.environ.get("PIEZA_MB", "95")) * 1024 * 1024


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
    for nombre, (destino, so) in PROPIOS.items():
        p = os.path.join(carpeta, nombre)
        if not os.path.exists(p):
            continue
        a = {"destino": destino, "url": base + nombre, "sha1": sha1(p), "tam": os.path.getsize(p)}
        if so:
            a["so"] = so
        if nombre in EXTRAER:
            a["extraer"] = EXTRAER[nombre]
        archivos.append(a)
    # videos: se parten en piezas
    vids = sys.argv[4] if len(sys.argv) > 4 else None
    dv = os.path.join(carpeta, "videos")
    if vids:
        os.makedirs(dv, exist_ok=True)
        for n in sorted(os.listdir(dv)):
            os.remove(os.path.join(dv, n))
        for n in sorted(os.listdir(vids)):
            if not n.endswith(".mp4"):
                continue
            p = os.path.join(vids, n)
            partes = []
            with open(p, "rb") as f:
                i = 0
                while True:
                    b = f.read(PIEZA)
                    if not b:
                        break
                    pn = f"{n}.{i:02d}"
                    with open(os.path.join(dv, pn), "wb") as o:
                        o.write(b)
                    partes.append({"url": f"{base}videos/{pn}", "sha1": hashlib.sha1(b).hexdigest(), "tam": len(b)})
                    i += 1
            archivos.append({"destino": f"premios/videos/{n}", "sha1": sha1(p), "tam": os.path.getsize(p), "partes": partes})
    # voces de la prensa (modelos de Piper): todo lo que haya en voces/
    for sub in ("voces",):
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
