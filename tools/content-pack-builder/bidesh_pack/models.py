"""Strict Pydantic v2 models with Official Domain Allowlist Gate & Zero-Guess Gate."""
from __future__ import annotations

from datetime import date
from typing import Literal
from urllib.parse import urlparse

from pydantic import BaseModel, Field, model_validator


class Provenance(BaseModel):
    source_authority: str = Field(min_length=3)
    source_url: str
    last_verified_at: date
    verification_status: Literal["verified_official", "requires_official_portal_check"]


class AllowlistDomain(BaseModel):
    domain: str
    country_iso2: str = Field(min_length=2, max_length=2)
    authority_name: str
    category: Literal["nepal_gov", "foreign_gov", "vfs_authorized"]


class OfficialDomainAllowlist(BaseModel):
    version: str
    last_verified_at: date
    domains: list[AllowlistDomain]

    def allowed_hosts(self) -> set[str]:
        return {d.domain.lower() for d in self.domains}

    def is_url_allowed(self, url: str | None) -> bool:
        if url is None:
            return True
        parsed = urlparse(url)
        if parsed.scheme != "https":
            return False
        host = (parsed.hostname or "").lower()
        return host in self.allowed_hosts()


class NepalAuthority(BaseModel):
    authority_id: str
    name_np: str
    name_en: str
    primary_url: str
    secondary_url: str | None = None
    sms_shortcode: str | None = None
    sms_format_np: str | None = None
    hotline: str | None = None
    governing_law_np: str
    provenance: Provenance


class EmbassyMission(BaseModel):
    mission_id: str
    mission_type: Literal["embassy", "consulate_general", "un_mission", "mofa_hq"]
    name_np: str
    name_en: str
    host_country_iso2: str = Field(min_length=2, max_length=2)
    city_en: str
    city_np: str
    official_portal_url: str | None = None
    emergency_phone: str | None = None
    accredited_countries_iso2: list[str]
    provenance: Provenance


class CountryRecord(BaseModel):
    iso2: str = Field(min_length=2, max_length=2)
    iso3: str = Field(min_length=3, max_length=3)
    name_en: str
    name_np: str
    search_aliases: str
    continent_np: str
    continent_en: str
    lat: float = Field(ge=-90.0, le=90.0)
    lon: float = Field(ge=-180.0, le=180.0)
    currency_code: str = Field(min_length=3, max_length=3)
    is_top_corridor: bool
    passport_entry_type: Literal["visa_required", "evisa", "on_arrival", "visa_free"]
    responsible_mission_id: str
    official_visa_portal_url: str | None = None
    status_check_url: str | None = None
    provenance: Provenance


class VisaPathway(BaseModel):
    pathway_id: str
    country_iso2: str = Field(min_length=2, max_length=2)
    visa_category: Literal["work", "student", "visit", "dependent", "skilled_pr", "seasonal", "g2g", "transit"]
    title_np: str
    title_en: str
    official_portal_url: str | None = None
    status_check_url: str | None = None
    nepal_steps_np: list[str] = Field(min_length=1)
    foreign_steps_np: list[str] = Field(min_length=1)
    documents_np: list[str] = Field(min_length=1)
    scam_alerts_np: list[str] = Field(min_length=1)
    provenance: Provenance


class LegalFeeRule(BaseModel):
    fee_id: str
    country_iso2: str = Field(min_length=2, max_length=2)
    pathway_type: str
    label_np: str
    label_en: str
    currency_code: str = Field(min_length=3, max_length=3)
    amount_minor: int | None = Field(default=None, ge=0)
    is_estimate: bool
    notes_np: str
    provenance: Provenance

    @model_validator(mode="after")
    def zero_guess_gate(self) -> "LegalFeeRule":
        """Reject any fabricated numeric fee when verification_status != verified_official."""
        if self.provenance.verification_status == "requires_official_portal_check" and self.amount_minor is not None:
            raise ValueError(
                f"Zero-Guess Gate violation on {self.fee_id}: amount_minor must be null when verification_status is requires_official_portal_check"
            )
        return self


class RedFlagRule(BaseModel):
    rule_id: str
    module: Literal["mrz", "qr_url", "pdf_metadata", "contact_payment", "nepal_fea_2064", "consistency"]
    severity: Literal["CRITICAL_RED_FLAG", "HIGH_RISK", "CAUTION"]
    title_np: str
    explanation_np: str
    legal_basis_np: str
    provenance: Provenance


def validate_allowlist_gate(allowlist: OfficialDomainAllowlist, urls: list[tuple[str, str | None]]) -> None:
    """Reject any record whose source_url or portal URL is not on the verified government allowlist."""
    for context, url in urls:
        if url is not None and not allowlist.is_url_allowed(url):
            raise ValueError(f"Official Domain Allowlist Gate rejected '{url}' in {context}")
