from __future__ import annotations

import contextlib
import importlib.util
import io
from pathlib import Path
import sys
import tempfile
import unittest
from unittest import mock

VERIFIER_PATH = Path(__file__).resolve().parents[1] / "verify_core_contracts.py"
SPEC = importlib.util.spec_from_file_location("verify_core_contracts", VERIFIER_PATH)
VERIFIER = importlib.util.module_from_spec(SPEC)
assert SPEC and SPEC.loader
sys.modules["verify_core_contracts"] = VERIFIER
SPEC.loader.exec_module(VERIFIER)


def _seed_minimal_core(root: Path) -> None:
    (root / "gradle.properties").write_text("RELEASE_VERSION = 1.0.6\nmodId = miaokatzecore\n", encoding="utf-8")
    (root / "dependencies.gradle").write_text("def p = ['290': [], '291': [], '292': [], '293': []]\n", encoding="utf-8")
    (root / "build.gradle.kts").write_text('mainClass = "com.miaokatze.miaokatzecore.CoreContracts"\n', encoding="utf-8")
    (root / "README.md").write_text(
        "# Core\n-PmiaokatzeCoreDevJar=a -PmiaokatzeCoreTestlabDevJar=b -PmiaokatzeCoreRepository=c\n", encoding="utf-8"
    )
    for rel in VERIFIER.REQUIRED_LEGAL_FILES:
        fp = root / rel
        fp.parent.mkdir(parents=True, exist_ok=True)
        fp.write_text("license\n", encoding="utf-8")
    core_test = root / "src/test/java/com/miaokatze/miaokatzecore/CoreContracts.java"
    core_test.parent.mkdir(parents=True, exist_ok=True)
    core_test.write_text("public class CoreContracts { public static void main(String[] a) { SubContracts.run(); } }\n", encoding="utf-8")
    sub_test = root / "src/test/java/com/miaokatze/miaokatzecore/SubContracts.java"
    sub_test.write_text("public class SubContracts { static void run() {} }\n", encoding="utf-8")
    api = root / "src/main/java/com/miaokatze/miaokatzecore/api/PureApi.java"
    api.parent.mkdir(parents=True, exist_ok=True)
    api.write_text("package com.miaokatze.miaokatzecore.api;\npublic final class PureApi {}\n", encoding="utf-8")


class CoreContractsVerifierTests(unittest.TestCase):
    def test_valid_core_and_real_repo_pass(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            _seed_minimal_core(root)
            self.assertEqual(VERIFIER.verify_core_repo(root), [])
        real_core = Path(__file__).resolve().parents[2]
        self.assertEqual(VERIFIER.verify_core_repo(real_core), [])

    def test_catches_orphan_contract_and_api_client_import(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            _seed_minimal_core(root)
            orphan = root / "src/test/java/com/miaokatze/miaokatzecore/OrphanContracts.java"
            orphan.write_text("public class OrphanContracts { public static void main(String[] a) {} }\n", encoding="utf-8")
            bad_api = root / "src/main/java/com/miaokatze/miaokatzecore/api/LeakyApi.java"
            bad_api.write_text(
                "package com.miaokatze.miaokatzecore.api;\nimport org.lwjgl.opengl.GL11;\npublic class LeakyApi {}\n",
                encoding="utf-8",
            )
            rules = {f.rule for f in VERIFIER.verify_core_repo(root)}
            self.assertIn("contracts.orphan_test", rules)
            self.assertIn("api.client_import", rules)

    def test_catches_missing_legal_file_and_platform_pin(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            _seed_minimal_core(root)
            (root / "NOTICE.md").unlink()
            (root / "dependencies.gradle").write_text("def p = ['290': [], '291': [], '292': []]\n", encoding="utf-8")
            findings = VERIFIER.verify_core_repo(root)
            rules = {f.rule for f in findings}
            self.assertIn("legal.missing_file", rules)
            self.assertIn("gradle.missing_platform_pin", rules)
            self.assertTrue(any("'293'" in f.message for f in findings))

    def test_catches_duplicate_wiring_and_retired_maven_url(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            _seed_minimal_core(root)
            (root / "build.gradle.kts").write_text(
                'mainClass = "com.miaokatze.miaokatzecore.CoreContracts"\n'
                'mainClass = "com.miaokatze.miaokatzecore.SubContracts"\n',
                encoding="utf-8",
            )
            (root / "README.md").write_text("# Core\nGTNH 2.9.0 RC-2\nMIAOKATZE-Core/maven/\n", encoding="utf-8")
            rules = {f.rule for f in VERIFIER.verify_core_repo(root)}
            self.assertIn("contracts.duplicate_wiring", rules)
            self.assertIn("readme.missing_core_input", rules)
            self.assertIn("readme.retired_maven_url", rules)
            self.assertIn("readme.stale_platform", rules)

    def test_with_mod_lint_fails_when_shared_tools_missing(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            repo = Path(tmp) / "standalone"
            repo.mkdir()
            _seed_minimal_core(repo)
            out_ok, err_ok = io.StringIO(), io.StringIO()
            with contextlib.redirect_stdout(out_ok), contextlib.redirect_stderr(err_ok):
                rc_ok = VERIFIER.main(["--repo", str(repo)])
            self.assertEqual(rc_ok, 0)
            self.assertIn("CORE_CONTRACTS_VERIFIER_OK", out_ok.getvalue())
            out, err = io.StringIO(), io.StringIO()
            with mock.patch.object(VERIFIER, "_find_codegt_tools", return_value=None):
                with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
                    rc = VERIFIER.main(["--repo", str(repo), "--with-mod-lint"])
            self.assertEqual(rc, 2)
            self.assertIn("[ERROR]", err.getvalue())
            self.assertNotIn("CORE_CONTRACTS_VERIFIER_OK", out.getvalue())

    def test_with_mod_lint_propagates_nonzero_exit_without_ok(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            repo = Path(tmp) / "standalone"
            repo.mkdir()
            _seed_minimal_core(repo)
            fake_lint = Path(tmp) / "fake_mod_lint.py"
            fake_lint.write_text("import sys\nsys.exit(3)\n", encoding="utf-8")
            out, err = io.StringIO(), io.StringIO()
            with mock.patch.object(VERIFIER, "_find_codegt_tools", return_value=fake_lint):
                with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
                    rc = VERIFIER.main(["--repo", str(repo), "--with-mod-lint"])
            self.assertEqual(rc, 3)
            self.assertNotIn("CORE_CONTRACTS_VERIFIER_OK", out.getvalue())

    def test_with_mod_lint_succeeds_when_mod_lint_returns_zero(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            repo = Path(tmp) / "standalone"
            repo.mkdir()
            _seed_minimal_core(repo)
            fake_lint = Path(tmp) / "fake_mod_lint.py"
            fake_lint.write_text("import sys\nsys.exit(0)\n", encoding="utf-8")
            out, err = io.StringIO(), io.StringIO()
            with mock.patch.object(VERIFIER, "_find_codegt_tools", return_value=fake_lint):
                with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
                    rc = VERIFIER.main(["--repo", str(repo), "--with-mod-lint"])
            self.assertEqual(rc, 0)
            self.assertIn("CORE_CONTRACTS_VERIFIER_OK", out.getvalue())


if __name__ == "__main__":
    unittest.main()
