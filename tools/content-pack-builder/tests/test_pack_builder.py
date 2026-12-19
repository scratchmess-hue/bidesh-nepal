"""Pytest suite for BIDESH Content Pack Builder: Allowlist Gate, Zero-Guess Gate, Ed25519 & SQLite."""
from __future__ import annotations

import json
import sqlite3
from pathlib import Path

import pytest
from pydantic import ValidationError

from bidesh_pack.builder import build_sqlite_pack, load_and_validate
from bidesh_pack.models import LegalFeeRule, OfficialDomainAllowlist, validate_allowlist_gate
from bidesh_pack.signer import generate_ed25519_keypair, sha256_file, sign_manifest, verify_signed_manifest

ROOT = Path(__file__).resolve().parents[3]
SEED_DIR = ROOT / "data" / "seed"


def test_seed_data_validates_and_builds_sqlite(tmp_path: Path) -> None:
    validated = load_and_validate(SEED_DIR)
    assert len(validated["countries"]) == 195
    assert len(validated["missions"]) >= 30
    assert len(validated["pathways"]) >= 11

    db_path = tmp_path / "test_pack.db"
    build_sqlite_pack(validated, db_path)
    conn = sqlite3.connect(str(db_path))
    count = conn.execute("SELECT COUNT(*) FROM countries").fetchone()[0]
    fts_hits = conn.execute("SELECT iso2 FROM countries_fts WHERE countries_fts MATCH 'dubai'").fetchall()
    conn.close()
    assert count == 195
    assert ("AE",) in fts_hits


def test_allowlist_gate_rejects_non_gov_url() -> None:
    allowlist = OfficialDomainAllowlist.model_validate_json(
        (SEED_DIR / "official_domain_allowlist.json").read_text(encoding="utf-8")
    )
    with pytest.raises(ValueError, match="Official Domain Allowlist Gate rejected"):
        validate_allowlist_gate(allowlist, [("test", "https://icp-uae-check.com/verify")])


def test_zero_guess_gate_rejects_fabricated_fee() -> None:
    with pytest.raises(ValidationError, match="Zero-Guess Gate"):
        LegalFeeRule.model_validate({
            "fee_id": "bad_fee",
            "country_iso2": "AE",
            "pathway_type": "work",
            "label_np": "नक्कली शुल्क",
            "label_en": "Fake Fee",
            "currency_code": "AED",
            "amount_minor": 50000,
            "is_estimate": False,
            "notes_np": "test",
            "provenance": {
                "source_authority": "Test",
                "source_url": "https://smartservices.icp.gov.ae/",
                "last_verified_at": "2026-12-20",
                "verification_status": "requires_official_portal_check",
            },
        })


def test_ed25519_tamper_rejected(tmp_path: Path) -> None:
    priv = tmp_path / "priv.pem"
    pub = tmp_path / "pub.b64"
    generate_ed25519_keypair(priv, pub)
    pub_b64 = pub.read_text(encoding="utf-8")

    manifest = {"pack_version": "1.0.0", "sha256": "abc123"}
    signed = sign_manifest(manifest, priv)
    assert verify_signed_manifest(signed, pub_b64) is True

    signed["manifest"]["sha256"] = "tampered_hash"
    assert verify_signed_manifest(signed, pub_b64) is False
