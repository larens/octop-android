from __future__ import annotations

import unittest

from install_octop_health_role import (
    CATALOG_ENTRY,
    HEALTH_TOOLS,
    KIND,
    ROLE_CARD,
    STDIO_RAISE,
    merge_catalog,
    patch_builder_source,
)


class HealthCatalogTests(unittest.TestCase):
    def test_catalog_merge_is_additive_and_idempotent(self) -> None:
        original = {
            "version": 1,
            "connectors": [
                {"kind": "china-holidays", "mcp_mode": "stdio"},
                {"kind": KIND, "mcp_mode": "remote"},
            ],
        }

        first = merge_catalog(original)
        second = merge_catalog(first)

        self.assertEqual(first, second)
        kinds = [row["kind"] for row in first["connectors"]]
        self.assertEqual(["china-holidays", KIND], kinds)
        self.assertEqual("stdio", first["connectors"][1]["mcp_mode"])
        self.assertEqual("remote", original["connectors"][1]["mcp_mode"])

    def test_catalog_tools_and_role_card_stay_aligned(self) -> None:
        self.assertEqual(HEALTH_TOOLS, CATALOG_ENTRY["allowed_tools"])
        self.assertEqual([KIND], ROLE_CARD["mcp_servers"])
        self.assertEqual({KIND: HEALTH_TOOLS}, ROLE_CARD["mcp_tools"])
        self.assertEqual("anonymous", CATALOG_ENTRY["auth_kind"])
        self.assertEqual("stdio", CATALOG_ENTRY["mcp_mode"])

    def test_builder_patch_is_idempotent_and_binds_the_owner(self) -> None:
        source = f"def _build_stdio_spec(entry, creds):\n{STDIO_RAISE}\n"

        first = patch_builder_source(source)
        second = patch_builder_source(first)

        self.assertEqual(first, second)
        self.assertEqual(1, first.count('if entry.kind == "octop-health":'))
        self.assertIn("OCTOP_HEALTH_AGENT_ID", first)
        self.assertIn("OCTOP_HEALTH_USER_ID", first)
        self.assertIn("octop.infra.connectors.octop_health_mcp", first)
        self.assertIn(STDIO_RAISE, first)

    def test_builder_patch_rejects_unknown_layout(self) -> None:
        with self.assertRaises(ValueError):
            patch_builder_source("def _build_stdio_spec(entry, creds):\n    pass\n")


if __name__ == "__main__":
    unittest.main()
