#!/usr/bin/env python3
"""
Genera fixtures/dev-overlay.json: datos SINTÉTICOS para desarrollo.

Por qué existe: en la base real todavía no hay ningún negocio premium, ni menús,
ni fotos, ni promociones vigentes, ni calificaciones con los 3 votos que exige el
umbral. Con solo datos reales, la mitad de la ficha (galería, menú, ofertas,
WhatsApp, actualización del día, calificación) nunca se pinta, así que no se
puede verificar ni en el emulador ni en el simulador.

El overlay marca como Pro a unos cuantos negocios reales y les cuelga contenido
inventado. El FakeVvnDataSource solo lo aplica cuando se le pide explícitamente,
y la UI muestra una banda de aviso. Se borra cuando la API esté conectada o
cuando existan negocios Pro de verdad.

    python3 scripts/make_dev_overlay.py
"""
from __future__ import annotations

import json
import pathlib
from datetime import datetime, timedelta, timezone

ROOT = pathlib.Path(__file__).resolve().parent.parent
FIXTURES = ROOT / "fixtures"


def iso(dt: datetime) -> str:
    return dt.astimezone(timezone.utc).isoformat().replace("+00:00", "Z")


def main() -> int:
    now = datetime.now(timezone.utc)
    venues: list[dict] = []
    for slug in ("capital-norte", "valle-imperial"):
        venues += json.loads((FIXTURES / f"fracc-{slug}.json").read_text())["venues"]

    def pick(kind: str, want: int, *, in_plaza: bool) -> list[dict]:
        """Elige negocios reales, de forma determinista (orden por id)."""
        pool = sorted(
            (v for v in venues
             if v["type"] == kind
             and v["opening_hours"]
             and bool(v["plaza_id"]) == in_plaza),
            key=lambda v: v["id"],
        )
        return pool[:want]

    food = pick("food", 3, in_plaza=True)
    service = pick("service", 2, in_plaza=True)
    product = pick("product", 2, in_plaza=True)
    promoted = food + service + product

    premium_ids = [v["id"] for v in promoted]

    menu_items: dict[str, list[dict]] = {}
    for venue in food:
        vid = venue["id"]
        menu_items[vid] = [
            {"id": f"{vid}-m1", "venue_id": vid, "name": "Orden de tacos (3 pzas)",
             "description": "Al pastor, con piña y cebolla", "price": 75.0,
             "image_url": None, "category": "Para comer", "is_available": True,
             "order": 1, "created_at": iso(now)},
            {"id": f"{vid}-m2", "venue_id": vid, "name": "Quesadilla de la casa",
             "description": None, "price": 68.0, "image_url": None,
             "category": "Para comer", "is_available": True, "order": 2,
             "created_at": iso(now)},
            {"id": f"{vid}-m3", "venue_id": vid, "name": "Agua de horchata 1 L",
             "description": "Hecha en casa, sin conservadores", "price": 45.0,
             "image_url": None, "category": "Bebidas", "is_available": True,
             "order": 3, "created_at": iso(now)},
            {"id": f"{vid}-m4", "venue_id": vid, "name": "Postre del día",
             "description": None, "price": None, "image_url": None,
             "category": "Postres", "is_available": True, "order": 4,
             "created_at": iso(now)},
        ]

    services: dict[str, list[dict]] = {}
    for venue in service:
        vid = venue["id"]
        services[vid] = [
            {"id": f"{vid}-s1", "venue_id": vid, "name": "Corte de cabello",
             "description": "Incluye lavado y peinado", "price": 180.0,
             "duration": 45, "image_url": None, "is_available": True,
             "order": 1, "created_at": iso(now)},
            {"id": f"{vid}-s2", "venue_id": vid, "name": "Tinte completo",
             "description": None, "price": 850.0, "duration": 120,
             "image_url": None, "is_available": True, "order": 2,
             "created_at": iso(now)},
            {"id": f"{vid}-s3", "venue_id": vid, "name": "Consulta y diagnóstico",
             "description": "Sin costo al agendar servicio", "price": None,
             "duration": 20, "image_url": None, "is_available": True,
             "order": 3, "created_at": iso(now)},
        ]

    # Promociones que cubren los tres bordes de la vigencia a propósito:
    # una que termina en horas, una que termina mañana, una de fecha lejana.
    promotions: dict[str, list[dict]] = {}
    windows = [
        ("Termina en horas", now + timedelta(hours=5)),
        ("Termina mañana", now + timedelta(hours=30)),
        ("Vigencia larga", now + timedelta(days=12)),
    ]
    for index, venue in enumerate(promoted[:3]):
        vid = venue["id"]
        label, ends = windows[index]
        promotions[vid] = [
            {"id": f"{vid}-p1", "venue_id": vid, "kind": "promo",
             "title": "2x1 en bebidas de 4 a 7 de la tarde",
             "description": f"Solo en mostrador. ({label})",
             "discount_label": "2x1", "code": None, "image_url": None,
             "terms": "No acumulable con otras promociones.",
             "starts_at": iso(now - timedelta(days=2)), "ends_at": iso(ends),
             "is_active": True, "views": 0, "taps": 0,
             "created_at": iso(now - timedelta(days=2)), "updated_at": iso(now)},
            {"id": f"{vid}-p2", "venue_id": vid, "kind": "coupon",
             "title": "$50 de descuento en tu primera compra",
             "description": "Muestra el código en caja.",
             "discount_label": "-$50", "code": "VECINO50", "image_url": None,
             "terms": "Compra mínima de $300. Un cupón por persona.",
             "starts_at": None, "ends_at": iso(ends),
             "is_active": True, "views": 0, "taps": 0,
             "created_at": iso(now - timedelta(days=1)), "updated_at": iso(now)},
        ]

    # Actualización del día: una vigente y una ya caducada, para ver que la
    # caducada NO se pinta aunque venga con datos.
    daily_updates = {}
    if len(promoted) >= 2:
        daily_updates[promoted[0]["id"]] = {
            "text": "Hoy tenemos barbacoa desde las 8 de la mañana. "
                    "Quedan pocas órdenes.",
            "image_url": None,
            "updated_at": iso(now - timedelta(hours=2)),
        }
        daily_updates[promoted[1]["id"]] = {
            "text": "ESTA NO DEBE APARECER: tiene más de 24 h.",
            "image_url": None,
            "updated_at": iso(now - timedelta(hours=31)),
        }

    # Contactos. En la base real **ningún** negocio tiene teléfono, sitio ni
    # Instagram capturado, así que la barra de acción inferior y el enlace de
    # Instagram no se pintan nunca y no hay forma de verificarlos. Los números
    # son del patrón ficticio 555, imposible de confundir con uno real.
    contacts = {}
    for index, venue in enumerate(promoted):
        if index == len(promoted) - 1:
            # Uno con CTA de sitio web, para ejercitar la otra rama de la barra.
            contacts[venue["id"]] = {
                "cta": "website",
                "website_url": "https://vivevallenorte.com",
                "phone": None,
                "instagram": None,
            }
        else:
            contacts[venue["id"]] = {
                "cta": "whatsapp",
                "phone": "3355555555",
                "instagram": "vivevallenorte" if index == 0 else None,
                "website_url": None,
            }

    # Calificaciones: una arriba del umbral, una justo abajo (2 votos) para ver
    # que el promedio se oculta y el conteo no.
    ratings = {}
    if len(promoted) >= 3:
        ratings[promoted[0]["id"]] = {"rating_sum": 42, "rating_count": 9}
        ratings[promoted[1]["id"]] = {"rating_sum": 23, "rating_count": 5}
        ratings[promoted[2]["id"]] = {"rating_sum": 9, "rating_count": 2}

    overlay = {
        "_warning": "DATOS SINTÉTICOS SOLO PARA DESARROLLO. No son reales. "
                    "Generado por scripts/make_dev_overlay.py. Borrar cuando la "
                    "API esté conectada o cuando existan negocios Pro reales.",
        "generated_at": iso(now),
        "premium_venue_ids": premium_ids,
        "menu_items": menu_items,
        "services": services,
        "promotions": promotions,
        "daily_updates": daily_updates,
        "ratings": ratings,
        "contacts": contacts,
    }
    (FIXTURES / "dev-overlay.json").write_text(
        json.dumps(overlay, ensure_ascii=False, indent=1, sort_keys=True)
    )

    print(f"premium sintéticos: {len(premium_ids)}")
    print(f"  con menú: {len(menu_items)} · con servicios: {len(services)}")
    print(f"  con promos: {len(promotions)} · con aviso del día: {len(daily_updates)}")
    print(f"  con calificación: {len(ratings)} · con contacto: {len(contacts)}")
    for vid in premium_ids:
        name = next(v["name"] for v in venues if v["id"] == vid)
        print(f"   - {name}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
