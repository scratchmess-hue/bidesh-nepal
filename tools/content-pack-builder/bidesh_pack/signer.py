"""Ed25519 signing and verification for BIDESH offline content packs."""
from __future__ import annotations

import base64
import hashlib
import json
from pathlib import Path

from cryptography.exceptions import InvalidSignature
from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey, Ed25519PublicKey


def generate_ed25519_keypair(private_pem_path: Path, public_raw_b64_path: Path) -> None:
    private_key = Ed25519PrivateKey.generate()
    public_key = private_key.public_key()

    private_pem = private_key.private_bytes(
        encoding=serialization.Encoding.PEM,
        format=serialization.PrivateFormat.PKCS8,
        encryption_algorithm=serialization.NoEncryption(),
    )
    private_pem_path.parent.mkdir(parents=True, exist_ok=True)
    private_pem_path.write_bytes(private_pem)

    public_raw = public_key.public_bytes(
        encoding=serialization.Encoding.Raw,
        format=serialization.PublicFormat.Raw,
    )
    public_raw_b64_path.parent.mkdir(parents=True, exist_ok=True)
    public_raw_b64_path.write_text(base64.b64encode(public_raw).decode("ascii"), encoding="utf-8")


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        while chunk := f.read(65536):
            h.update(chunk)
    return h.hexdigest()


def sign_manifest(manifest: dict, private_pem_path: Path) -> dict:
    private_key = serialization.load_pem_private_key(private_pem_path.read_bytes(), password=None)
    assert isinstance(private_key, Ed25519PrivateKey)
    canonical = json.dumps(manifest, sort_keys=True, separators=(",", ":"), ensure_ascii=False).encode("utf-8")
    sig = private_key.sign(canonical)
    return {
        "manifest": manifest,
        "signature_b64": base64.b64encode(sig).decode("ascii"),
    }


def verify_signed_manifest(signed_payload: dict, public_raw_b64: str) -> bool:
    try:
        pub_bytes = base64.b64decode(public_raw_b64.strip())
        public_key = Ed25519PublicKey.from_public_bytes(pub_bytes)
        canonical = json.dumps(
            signed_payload["manifest"], sort_keys=True, separators=(",", ":"), ensure_ascii=False
        ).encode("utf-8")
        sig = base64.b64decode(signed_payload["signature_b64"])
        public_key.verify(sig, canonical)
        return True
    except (InvalidSignature, KeyError, ValueError):
        return False
