#!/usr/bin/env python3
"""
Captura fixtures reales de Supabase y los escribe con la FORMA EXACTA que va a
devolver /api/v1/*, no con las filas planas de Postgres.

Se corre a mano, rara vez:

    python3 scripts/capture_fixtures.py --env ../ClickLocalWebApp/.env.local

Usa la clave publishable (anon) y solo lee. La RLS ya permite lectura pública de
venues, plazas, parques y fraccionamientos, que es lo mismo que sirve el sitio.

El mapeo replica `rowToVenue` de src/services/venues.ts. Cuando la API exista,
este script se borra: su única razón de ser es no bloquear la UI mientras no hay
endpoints.
"""
from __future__ import annotations

import argparse
import json
import os
import pathlib
import sys
import urllib.parse
import urllib.request
from datetime import datetime, timedelta, timezone

DAILY_UPDATE_TTL = timedelta(hours=24)


def read_env(path: pathlib.Path) -> dict[str, str]:
    out: dict[str, str] = {}
    for line in path.read_text().splitlines():
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        out[key.strip()] = value.strip().strip('"').strip("'")
    return out


class Supabase:
    def __init__(self, url: str, key: str) -> None:
        self.url = url.rstrip("/")
        self.key = key

    def select(self, table: str, **params: str) -> list[dict]:
        query = urllib.parse.urlencode({"select": "*", **params})
        request = urllib.request.Request(
            f"{self.url}/rest/v1/{table}?{query}",
            headers={"apikey": self.key, "Authorization": f"Bearer {self.key}"},
        )
        with urllib.request.urlopen(request, timeout=45) as response:
            payload = json.load(response)
        if not isinstance(payload, list):
            raise SystemExit(f"{table}: respuesta inesperada {payload}")
        return payload


def parse_iso(value) -> datetime | None:
    if not value or not isinstance(value, str):
        return None
    try:
        return datetime.fromisoformat(value.replace("Z", "+00:00"))
    except ValueError:
        return None


def parse_opening_hours(raw) -> list[dict] | None:
    """Puerto de parseOpeningHours: rellena a 7 días, descarta formas inválidas."""
    if not isinstance(raw, list) or not raw:
        return None
    days = []
    for index in range(7):
        day = raw[index] if index < len(raw) else None
        if isinstance(day, dict):
            days.append({
                "closed": bool(day.get("closed")),
                "open": day["open"] if isinstance(day.get("open"), str) else "09:00",
                "close": day["close"] if isinstance(day.get("close"), str) else "18:00",
            })
        else:
            days.append({"closed": True, "open": "09:00", "close": "18:00"})
    return days


def is_promotion_live(promo: dict, now: datetime) -> bool:
    if not promo.get("is_active"):
        return False
    starts = parse_iso(promo.get("starts_at"))
    ends = parse_iso(promo.get("ends_at"))
    if starts and starts > now:
        return False
    if ends and ends <= now:          # fin EXCLUSIVO
        return False
    return True


def is_ficha_locked(row: dict) -> bool:
    """Regla canónica confirmada: capa solo a los locales de plaza."""
    return row.get("plaza_id") is not None and not row.get("is_premium")


def row_to_venue(row: dict, now: datetime, venue_ids_with_promo: set[str]) -> dict:
    daily_updated_at = row.get("daily_updated_at")
    daily_fresh = False
    timestamp = parse_iso(daily_updated_at)
    if timestamp is not None:
        daily_fresh = (now - timestamp) < DAILY_UPDATE_TTL
    has_daily = bool(row.get("daily_text") or row.get("daily_image_url"))

    catalog_updated_on = row.get("catalog_updated_on")
    catalog_pdf_url = (row.get("catalog_pdf_url") or "").strip() or None

    return {
        "id": row["id"],
        "name": row["name"],
        "type": row.get("type") or "product",
        "description": row.get("description") or "",
        "status": row.get("status") or "closed",
        "status_updated_at": row.get("status_updated_at"),
        "opening_hours": parse_opening_hours(row.get("opening_hours")),
        "status_override": row.get("status_override"),
        "status_override_until": row.get("status_override_until"),
        "is_active": bool(row.get("is_active")),
        "contact": {
            "phone": row.get("phone"),
            "bot_phone": row.get("bot_phone"),
            "instagram": row.get("instagram"),
            "cta": "website" if row.get("contact_cta") == "website" else "whatsapp",
            "website_url": row.get("website_url"),
        },
        "location": {
            "lat": row.get("lat") or 0.0,
            "lng": row.get("lng") or 0.0,
            "reference": row.get("location_reference") or "",
            "address": row.get("address"),
            "is_ambulatory": bool(row.get("is_ambulatory")),
            "is_closed_door": bool(row.get("is_closed_door")),
        },
        "media": {
            "logo_url": row.get("logo_url"),
            "cover_url": row.get("cover_url"),
        },
        "daily_update": {
            "text": row.get("daily_text"),
            "image_url": row.get("daily_image_url"),
            "updated_at": daily_updated_at,
        } if (has_daily and daily_fresh) else None,
        "stats": {
            "views": int(row.get("views") or 0),
            "whatsapp_taps": int(row.get("whatsapp_taps") or 0),
            "website_taps": int(row.get("website_taps") or 0),
            "rating_sum": int(row.get("rating_sum") or 0),
            "rating_count": int(row.get("rating_count") or 0),
        },
        "tags": row.get("tags") or [],
        "category": row.get("category"),
        "catalog_pdf_url": catalog_pdf_url,
        "catalog_updated_on": str(catalog_updated_on)[:10] if catalog_updated_on else None,
        "fraccionamiento_id": row.get("fraccionamiento_id"),
        "plaza_id": row.get("plaza_id"),
        "local_number": row.get("local_number"),
        "floor": row.get("floor"),
        "location_note": row.get("location_note"),
        "is_premium": bool(row.get("is_premium")),
        "is_featured": bool(row.get("is_featured")),
        "paid_until": row.get("paid_until"),
        "is_deprioritized": bool(row.get("is_deprioritized")),
        "created_at": row.get("created_at"),
        "updated_at": row.get("updated_at"),
        # Lo que resuelve el servidor:
        "is_pro": not is_ficha_locked(row),
        "has_promo": row["id"] in venue_ids_with_promo,
    }


def source_order_key(row: dict):
    """is_deprioritized asc → is_featured desc → status desc → name asc."""
    return (
        1 if row.get("is_deprioritized") else 0,
        0 if row.get("is_featured") else 1,
        0 if row.get("status") == "open" else 1,
        (row.get("name") or "").lower(),
    )


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--env", default="../ClickLocalWebApp/.env.local")
    parser.add_argument("--out", default="fixtures")
    args = parser.parse_args()

    root = pathlib.Path(__file__).resolve().parent.parent
    env_path = (root / args.env).resolve() if not os.path.isabs(args.env) else pathlib.Path(args.env)
    env = read_env(env_path)
    url = env.get("NEXT_PUBLIC_SUPABASE_URL")
    key = env.get("NEXT_PUBLIC_SUPABASE_PUBLISHABLE_DEFAULT_KEY")
    if not url or not key:
        print("Faltan NEXT_PUBLIC_SUPABASE_URL / _PUBLISHABLE_DEFAULT_KEY", file=sys.stderr)
        return 1

    db = Supabase(url, key)
    now = datetime.now(timezone.utc)
    out_dir = root / args.out
    out_dir.mkdir(parents=True, exist_ok=True)

    fraccionamientos = db.select("fraccionamientos", order="name")
    plazas = db.select("plazas", order="name")
    parques = db.select("parques", order="name")
    announcement_rows = db.select("vvn_announcements", is_active="eq.true")
    # ⚠️ En la DB la columna se llama `body`, pero el tipo de TypeScript la
    # expone como `text` y la API respeta el nombre del tipo. Volcar la fila
    # cruda aquí haría que el modelo del núcleo no deserialice.
    announcements = [
        {
            "id": r["id"],
            "title": r.get("title") or "",
            "text": r.get("body") or r.get("text") or "",
            "is_active": bool(r.get("is_active")),
            "created_at": r.get("created_at"),
            "updated_at": r.get("updated_at"),
        }
        for r in announcement_rows
    ]
    promotions = db.select("promotions", is_active="eq.true")
    # La pared, al revés: aquí SOLO queremos los de fraccionamiento.
    venue_rows = db.select("venues", is_active="eq.true", fraccionamiento_id="not.is.null")

    live_promos = [p for p in promotions if is_promotion_live(p, now)]
    ids_with_promo = {p["venue_id"] for p in live_promos}

    venue_rows.sort(key=source_order_key)
    venues = [row_to_venue(r, now, ids_with_promo) for r in venue_rows]
    by_id = {v["id"]: v for v in venues}

    venue_ids = list(by_id)
    menu_items = db.select("menu_items", is_available="eq.true", order="order")
    services = db.select("services", is_available="eq.true", order="order")
    photos = db.select("venue_photos", order="order")

    def strip(rows, keys):
        return [{k: r.get(k) for k in keys} for r in rows if r.get("venue_id") in by_id]

    payload_fraccs = []
    for fracc in fraccionamientos:
        fid = fracc["id"]
        fracc_plazas = [p for p in plazas if p["fraccionamiento_id"] == fid]
        fracc_parques = [p for p in parques if p["fraccionamiento_id"] == fid]
        fracc_venues = [v for v in venues if v["fraccionamiento_id"] == fid]
        payload = {
            "fraccionamiento": fracc,
            "plazas": fracc_plazas,
            "parques": fracc_parques,
            "venues": fracc_venues,
            "announcements": announcements,
            "counts": {
                "venues": len(fracc_venues),
                "plazas": len(fracc_plazas),
                "parques": len(fracc_parques),
            },
        }
        path = out_dir / f"fracc-{fracc['slug']}.json"
        path.write_text(json.dumps(payload, ensure_ascii=False, indent=1, sort_keys=True))
        payload_fraccs.append((fracc["slug"], len(fracc_venues), len(fracc_plazas), len(fracc_parques)))

    (out_dir / "fraccionamientos.json").write_text(
        json.dumps(fraccionamientos, ensure_ascii=False, indent=1, sort_keys=True)
    )

    details = {}
    for vid, venue in by_id.items():
        plaza = next((p for p in plazas if p["id"] == venue["plaza_id"]), None)
        details[vid] = {
            "venue": venue,
            "menu_items": strip(
                [m for m in menu_items if m.get("venue_id") == vid],
                ["id", "venue_id", "name", "description", "price", "image_url",
                 "category", "is_available", "order", "created_at"],
            ),
            "services": strip(
                [s for s in services if s.get("venue_id") == vid],
                ["id", "venue_id", "name", "description", "price", "duration",
                 "image_url", "is_available", "order", "created_at"],
            ),
            "photos": strip(
                [p for p in photos if p.get("venue_id") == vid][:10],
                ["id", "venue_id", "url", "order", "created_at"],
            ),
            "promotions": [p for p in live_promos if p["venue_id"] == vid],
            "plaza": plaza,
        }
    (out_dir / "venue-details.json").write_text(
        json.dumps(details, ensure_ascii=False, indent=1, sort_keys=True)
    )

    print(f"fraccionamientos: {len(fraccionamientos)}")
    for slug, nv, npz, npq in payload_fraccs:
        print(f"  {slug}: {nv} negocios · {npz} plazas · {npq} parques")
    print(f"promos vigentes: {len(live_promos)} · fichas con detalle: {len(details)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
