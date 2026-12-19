"""Compile validated seed JSONs into an indexed SQLite + FTS5 pack and sign it."""
from __future__ import annotations

import json
import sqlite3
from datetime import datetime, timezone
from pathlib import Path

from bidesh_pack.models import (
    CountryRecord,
    EmbassyMission,
    LegalFeeRule,
    NepalAuthority,
    OfficialDomainAllowlist,
    RedFlagRule,
    VisaPathway,
    validate_allowlist_gate,
)
from bidesh_pack.signer import generate_ed25519_keypair, sha256_file, sign_manifest


def load_and_validate(seed_dir: Path) -> dict:
    allowlist = OfficialDomainAllowlist.model_validate_json(
        (seed_dir / "official_domain_allowlist.json").read_text(encoding="utf-8")
    )
    authorities = [
        NepalAuthority.model_validate(x)
        for x in json.loads((seed_dir / "nepal_authorities.json").read_text(encoding="utf-8"))
    ]
    missions = [
        EmbassyMission.model_validate(x)
        for x in json.loads((seed_dir / "mofa_missions.json").read_text(encoding="utf-8"))
    ]
    countries = [
        CountryRecord.model_validate(x)
        for x in json.loads((seed_dir / "countries_195.json").read_text(encoding="utf-8"))
    ]
    pathways = [
        VisaPathway.model_validate(x)
        for x in json.loads((seed_dir / "tier1_corridors.json").read_text(encoding="utf-8"))
    ]
    fees = [
        LegalFeeRule.model_validate(x)
        for x in json.loads((seed_dir / "nepal_statutory_fees.json").read_text(encoding="utf-8"))
    ]
    red_flags = [
        RedFlagRule.model_validate(x)
        for x in json.loads((seed_dir / "red_flag_rules.json").read_text(encoding="utf-8"))
    ]

    urls_to_check: list[tuple[str, str | None]] = []
    for a in authorities:
        urls_to_check.extend([
            (f"authority:{a.authority_id}.primary_url", a.primary_url),
            (f"authority:{a.authority_id}.secondary_url", a.secondary_url),
            (f"authority:{a.authority_id}.provenance", a.provenance.source_url),
        ])
    for m in missions:
        urls_to_check.extend([
            (f"mission:{m.mission_id}.portal", m.official_portal_url),
            (f"mission:{m.mission_id}.provenance", m.provenance.source_url),
        ])
    for c in countries:
        urls_to_check.extend([
            (f"country:{c.iso2}.portal", c.official_visa_portal_url),
            (f"country:{c.iso2}.status", c.status_check_url),
            (f"country:{c.iso2}.provenance", c.provenance.source_url),
        ])
    for p in pathways:
        urls_to_check.extend([
            (f"pathway:{p.pathway_id}.portal", p.official_portal_url),
            (f"pathway:{p.pathway_id}.status", p.status_check_url),
            (f"pathway:{p.pathway_id}.provenance", p.provenance.source_url),
        ])
    for f in fees:
        urls_to_check.append((f"fee:{f.fee_id}.provenance", f.provenance.source_url))
    for r in red_flags:
        urls_to_check.append((f"red_flag:{r.rule_id}.provenance", r.provenance.source_url))

    validate_allowlist_gate(allowlist, urls_to_check)

    return {
        "allowlist": allowlist,
        "authorities": authorities,
        "missions": missions,
        "countries": countries,
        "pathways": pathways,
        "fees": fees,
        "red_flags": red_flags,
    }


def build_sqlite_pack(validated: dict, out_db_path: Path) -> None:
    if out_db_path.exists():
        out_db_path.unlink()
    out_db_path.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(str(out_db_path))
    cur = conn.cursor()

    cur.executescript(
        """
        CREATE TABLE pack_meta (
            key TEXT PRIMARY KEY,
            value TEXT NOT NULL
        );

        CREATE TABLE official_domains (
            domain TEXT PRIMARY KEY,
            country_iso2 TEXT NOT NULL,
            authority_name TEXT NOT NULL,
            category TEXT NOT NULL
        );

        CREATE TABLE nepal_authorities (
            authority_id TEXT PRIMARY KEY,
            name_np TEXT NOT NULL,
            name_en TEXT NOT NULL,
            primary_url TEXT NOT NULL,
            secondary_url TEXT,
            sms_shortcode TEXT,
            sms_format_np TEXT,
            hotline TEXT,
            governing_law_np TEXT NOT NULL,
            source_authority TEXT NOT NULL,
            source_url TEXT NOT NULL,
            last_verified_at TEXT NOT NULL,
            verification_status TEXT NOT NULL
        );

        CREATE TABLE embassies (
            mission_id TEXT PRIMARY KEY,
            mission_type TEXT NOT NULL,
            name_np TEXT NOT NULL,
            name_en TEXT NOT NULL,
            host_country_iso2 TEXT NOT NULL,
            city_en TEXT NOT NULL,
            city_np TEXT NOT NULL,
            official_portal_url TEXT,
            emergency_phone TEXT,
            accredited_countries_json TEXT NOT NULL,
            source_authority TEXT NOT NULL,
            source_url TEXT NOT NULL,
            last_verified_at TEXT NOT NULL,
            verification_status TEXT NOT NULL
        );

        CREATE TABLE countries (
            iso2 TEXT PRIMARY KEY,
            iso3 TEXT NOT NULL,
            name_en TEXT NOT NULL,
            name_np TEXT NOT NULL,
            search_aliases TEXT NOT NULL,
            continent_np TEXT NOT NULL,
            continent_en TEXT NOT NULL,
            lat REAL NOT NULL,
            lon REAL NOT NULL,
            currency_code TEXT NOT NULL,
            is_top_corridor INTEGER NOT NULL,
            passport_entry_type TEXT NOT NULL,
            responsible_mission_id TEXT NOT NULL,
            official_visa_portal_url TEXT,
            status_check_url TEXT,
            source_authority TEXT NOT NULL,
            source_url TEXT NOT NULL,
            last_verified_at TEXT NOT NULL,
            verification_status TEXT NOT NULL
        );

        CREATE VIRTUAL TABLE countries_fts USING fts5(
            iso2 UNINDEXED,
            name_en,
            name_np,
            search_aliases,
            content='countries',
            content_rowid='rowid'
        );

        CREATE TABLE visa_pathways (
            pathway_id TEXT PRIMARY KEY,
            country_iso2 TEXT NOT NULL,
            visa_category TEXT NOT NULL,
            title_np TEXT NOT NULL,
            title_en TEXT NOT NULL,
            official_portal_url TEXT,
            status_check_url TEXT,
            nepal_steps_json TEXT NOT NULL,
            foreign_steps_json TEXT NOT NULL,
            documents_json TEXT NOT NULL,
            scam_alerts_json TEXT NOT NULL,
            source_authority TEXT NOT NULL,
            source_url TEXT NOT NULL,
            last_verified_at TEXT NOT NULL,
            verification_status TEXT NOT NULL
        );

        CREATE TABLE legal_fees (
            fee_id TEXT PRIMARY KEY,
            country_iso2 TEXT NOT NULL,
            pathway_type TEXT NOT NULL,
            label_np TEXT NOT NULL,
            label_en TEXT NOT NULL,
            currency_code TEXT NOT NULL,
            amount_minor INTEGER,
            is_estimate INTEGER NOT NULL,
            notes_np TEXT NOT NULL,
            source_authority TEXT NOT NULL,
            source_url TEXT NOT NULL,
            last_verified_at TEXT NOT NULL,
            verification_status TEXT NOT NULL
        );

        CREATE TABLE red_flag_rules (
            rule_id TEXT PRIMARY KEY,
            module TEXT NOT NULL,
            severity TEXT NOT NULL,
            title_np TEXT NOT NULL,
            explanation_np TEXT NOT NULL,
            legal_basis_np TEXT NOT NULL,
            source_authority TEXT NOT NULL,
            source_url TEXT NOT NULL,
            last_verified_at TEXT NOT NULL,
            verification_status TEXT NOT NULL
        );
        """
    )

    cur.execute("INSERT INTO pack_meta(key, value) VALUES (?, ?)", ("pack_version", "1.0.0"))
    cur.execute("INSERT INTO pack_meta(key, value) VALUES (?, ?)", ("last_verified_at", "2026-12-20"))

    for d in validated["allowlist"].domains:
        cur.execute(
            "INSERT INTO official_domains VALUES (?, ?, ?, ?)",
            (d.domain.lower(), d.country_iso2, d.authority_name, d.category),
        )

    for a in validated["authorities"]:
        cur.execute(
            "INSERT INTO nepal_authorities VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            (
                a.authority_id, a.name_np, a.name_en, a.primary_url, a.secondary_url,
                a.sms_shortcode, a.sms_format_np, a.hotline, a.governing_law_np,
                a.provenance.source_authority, a.provenance.source_url,
                a.provenance.last_verified_at.isoformat(), a.provenance.verification_status,
            ),
        )

    for m in validated["missions"]:
        cur.execute(
            "INSERT INTO embassies VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            (
                m.mission_id, m.mission_type, m.name_np, m.name_en, m.host_country_iso2,
                m.city_en, m.city_np, m.official_portal_url, m.emergency_phone,
                json.dumps(m.accredited_countries_iso2),
                m.provenance.source_authority, m.provenance.source_url,
                m.provenance.last_verified_at.isoformat(), m.provenance.verification_status,
            ),
        )

    for c in validated["countries"]:
        cur.execute(
            "INSERT INTO countries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            (
                c.iso2, c.iso3, c.name_en, c.name_np, c.search_aliases,
                c.continent_np, c.continent_en, c.lat, c.lon, c.currency_code,
                1 if c.is_top_corridor else 0, c.passport_entry_type, c.responsible_mission_id,
                c.official_visa_portal_url, c.status_check_url,
                c.provenance.source_authority, c.provenance.source_url,
                c.provenance.last_verified_at.isoformat(), c.provenance.verification_status,
            ),
        )

    cur.execute("INSERT INTO countries_fts(countries_fts) VALUES('rebuild')")

    for p in validated["pathways"]:
        cur.execute(
            "INSERT INTO visa_pathways VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            (
                p.pathway_id, p.country_iso2, p.visa_category, p.title_np, p.title_en,
                p.official_portal_url, p.status_check_url,
                json.dumps(p.nepal_steps_np, ensure_ascii=False),
                json.dumps(p.foreign_steps_np, ensure_ascii=False),
                json.dumps(p.documents_np, ensure_ascii=False),
                json.dumps(p.scam_alerts_np, ensure_ascii=False),
                p.provenance.source_authority, p.provenance.source_url,
                p.provenance.last_verified_at.isoformat(), p.provenance.verification_status,
            ),
        )

    for f in validated["fees"]:
        cur.execute(
            "INSERT INTO legal_fees VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            (
                f.fee_id, f.country_iso2, f.pathway_type, f.label_np, f.label_en,
                f.currency_code, f.amount_minor, 1 if f.is_estimate else 0, f.notes_np,
                f.provenance.source_authority, f.provenance.source_url,
                f.provenance.last_verified_at.isoformat(), f.provenance.verification_status,
            ),
        )

    for r in validated["red_flags"]:
        cur.execute(
            "INSERT INTO red_flag_rules VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            (
                r.rule_id, r.module, r.severity, r.title_np, r.explanation_np, r.legal_basis_np,
                r.provenance.source_authority, r.provenance.source_url,
                r.provenance.last_verified_at.isoformat(), r.provenance.verification_status,
            ),
        )

    conn.commit()
    conn.close()


def main() -> None:
    root = Path(__file__).resolve().parents[3]
    seed_dir = root / "data" / "seed"
    keys_dir = root / "tools" / "content-pack-builder" / "keys"
    priv_pem = keys_dir / "ed25519_private.pem"
    pub_b64 = keys_dir / "ed25519_public.b64"
    out_dir = root / "apps" / "android" / "app" / "src" / "main" / "assets" / "packs"
    out_db = out_dir / "bidesh_content_v1.db"
    out_manifest = out_dir / "bidesh_pack_manifest.json"

    if not priv_pem.exists() or not pub_b64.exists():
        generate_ed25519_keypair(priv_pem, pub_b64)

    validated = load_and_validate(seed_dir)
    build_sqlite_pack(validated, out_db)

    manifest = {
        "pack_version": "1.0.0",
        "db_filename": out_db.name,
        "sha256": sha256_file(out_db),
        "countries_count": len(validated["countries"]),
        "missions_count": len(validated["missions"]),
        "pathways_count": len(validated["pathways"]),
        "built_at": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
    }
    signed = sign_manifest(manifest, priv_pem)
    out_manifest.write_text(json.dumps(signed, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Built & signed {out_db} ({manifest['sha256'][:12]}...) with {manifest['countries_count']} countries.")


if __name__ == "__main__":
    main()
