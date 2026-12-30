#!/usr/bin/env python3
"""Executable contract and boundary verifier for MIAOKATZE-Core.

Enforces invariants that previously lived only in unstructured prose:
1. Every *Contracts.java under src/test/java is wired into Gradle check
   (directly, transitively via a wired umbrella runner, as an explicit
   compatibility task in dependencies.gradle, or declared in OPT_IN_GL_PROBES).
2. Shared com.miaokatze.miaokatzecore.api.* classes never import
   net.minecraft.client.* or org.lwjgl.*.
3. Required legal license files and Gradle platform metadata stay intact.
4. Both homepages link directly to complete, local developer documentation.
"""
from __future__ import annotations

import argparse
from collections import deque
from dataclasses import dataclass
from pathlib import Path
import re
import subprocess
import sys

OPT_IN_GL_PROBES = frozenset({"SceneOpacityNativeContracts"})
CLIENT_IMPORT_RE = re.compile(r"^\s*import\s+(?:static\s+)?(net\.minecraft\.client\.|org\.lwjgl\.)", re.MULTILINE)
REQUIRED_LEGAL_FILES = (
    "LICENSE",
    "LICENSE-CC-BY-NC-ND.txt",
    "AGPL-ADDITIONAL-TERMS.md",
    "AGPL-ADDITIONAL-TERMS.zh-CN.md",
    "NOTICE.md",
    "NOTICE.zh-CN.md",
    "legal/asset-notice.md",
    "legal/asset-notice.zh-CN.md",
    "legal/asset-scope.json",
    "src/main/resources/assets/miaokatzecore/textures/COPYRIGHT.txt",
    "src/main/resources/assets/miaoui/textures/COPYRIGHT.txt",
    "src/main/resources/META-INF/licenses/LED-Segment-ASCII.txt",
    "src/main/resources/META-INF/licenses/qrcodegen.txt",
)


@dataclass(frozen=True)
class CoreFinding:
    rule: str
    path: str
    message: str


def _read_document(repo: Path, rel: str, findings: list[CoreFinding]) -> str:
    # Check every path component explicitly, including on case-insensitive filesystems.
    path = repo
    for part in Path(rel).parts:
        if not path.is_dir() or not any(child.name == part for child in path.iterdir()):
            break
        path /= part
    else:
        if path.is_file() and repo in path.resolve().parents:
            text = path.read_text(encoding="utf-8", errors="replace")
            if "MIAOKATZE-Core/maven/" in text:
                findings.append(CoreFinding("readme.retired_maven_url", rel, "Remove the retired Core Maven branch URL"))
            if re.search(r"RC-?2|5\.09\.54\.205", text, re.I):
                findings.append(CoreFinding("readme.stale_platform", rel, "Obsolete GTNH 2.9.0 RC-2 / 5.09.54.205"))
            return re.sub(r"<!--.*?(?:-->|\Z)", "", text, flags=re.S)
    findings.append(CoreFinding("readme.missing_document", rel, "Missing document or wrong filename case"))
    return ""


def _verify_documentation(repo: Path) -> list[CoreFinding]:
    findings: list[CoreFinding] = []
    for home, suffix in (("README.md", ".en"), ("README.zh-CN.md", "")):
        guide = f"docs/DEVELOPMENT{suffix}.md"
        text = _read_document(repo, home, findings)
        # Only a standalone Markdown link counts, not an image, comment or code example.
        text = re.sub(r"^ {0,3}(`{3,}|~{3,})[^\n]*\n.*?(?:^ {0,3}\1[ \t]*$|\Z)", "", text, flags=re.M | re.S)
        link = rf"^\[[^][\n]+\]\((?:\./)?{re.escape(guide)}\)[ \t]*$"
        if not re.search(link, text, re.M):
            findings.append(CoreFinding("readme.missing_dev_link", home, f"Link directly to {guide}"))
            # An unlinked guide does not supply any accessible build parameters.
            content = ""
        else:
            content = _read_document(repo, guide, findings)
        for option in ("miaokatzeCoreDevJar", "miaokatzeCoreRepository", "miaokatzeCoreVersion"):
            if not re.search(rf"(?<!\w)-P{option}=[^`\s]+", content):
                findings.append(CoreFinding("readme.missing_core_input", guide, f"Document -P{option}= with a value"))
    return findings


def verify_core_repo(repo: Path) -> list[CoreFinding]:
    repo = repo.resolve()
    findings: list[CoreFinding] = []

    # 1. Gradle metadata & legal files
    props_file = repo / "gradle.properties"
    if not props_file.is_file():
        findings.append(CoreFinding("gradle.missing_properties", "gradle.properties", "Missing gradle.properties"))
    else:
        props_text = props_file.read_text(encoding="utf-8", errors="replace")
        if not re.search(r"^\s*RELEASE_VERSION\s*=\s*\S+", props_text, re.MULTILINE):
            findings.append(CoreFinding("gradle.missing_release_version", "gradle.properties", "RELEASE_VERSION missing"))
        if not re.search(r"^\s*modId\s*=\s*miaokatzecore\b", props_text, re.MULTILINE):
            findings.append(CoreFinding("gradle.wrong_mod_id", "gradle.properties", "modId must be miaokatzecore"))

    deps_file = repo / "dependencies.gradle"
    deps_text = deps_file.read_text(encoding="utf-8", errors="replace") if deps_file.is_file() else ""
    for pin in ("'290'", "'291'", "'292'", "'293'"):
        if pin not in deps_text:
            findings.append(
                CoreFinding(
                    "gradle.missing_platform_pin",
                    "dependencies.gradle",
                    f"Missing GTNH compatibility pin {pin}",
                )
            )

    for rel in REQUIRED_LEGAL_FILES:
        if not (repo / rel).is_file():
            findings.append(CoreFinding("legal.missing_file", rel, f"Required legal file missing: {rel}"))

    # 2. 100% *Contracts.java wiring check
    build_file = repo / "build.gradle.kts"
    build_text = build_file.read_text(encoding="utf-8", errors="replace") if build_file.is_file() else ""
    gradle_text = build_text + "\n" + deps_text

    test_root = repo / "src" / "test" / "java"
    contract_sources: dict[str, tuple[Path, str]] = {}
    if test_root.is_dir():
        for fp in sorted(test_root.rglob("*Contracts.java")):
            contract_sources[fp.stem] = (fp, fp.read_text(encoding="utf-8", errors="replace"))

    wired: set[str] = set()
    direct_in_build: set[str] = set()
    queue: deque[str] = deque()
    for name in contract_sources:
        if re.search(rf"\b{re.escape(name)}\b", build_text):
            direct_in_build.add(name)
        if re.search(rf"\b{re.escape(name)}\b", gradle_text):
            wired.add(name)
            queue.append(name)

    invoked_by_runner: dict[str, set[str]] = {}
    while queue:
        cur = queue.popleft()
        _, cur_src = contract_sources[cur]
        for candidate in contract_sources:
            if candidate == cur:
                continue
            if re.search(rf"\b{re.escape(candidate)}\b", cur_src):
                invoked_by_runner.setdefault(candidate, set()).add(cur)
                if candidate not in wired:
                    wired.add(candidate)
                    queue.append(candidate)

    for name, (fp, src) in sorted(contract_sources.items()):
        rel = fp.relative_to(repo).as_posix()
        if name in direct_in_build and name in invoked_by_runner:
            callers = ", ".join(sorted(invoked_by_runner[name]))
            findings.append(
                CoreFinding(
                    "contracts.duplicate_wiring",
                    rel,
                    f"{name} is registered in build.gradle.kts AND already invoked by {callers}; wire in one place only",
                )
            )
        if name in wired:
            continue
        if name in OPT_IN_GL_PROBES:
            if "Display.create" not in src and "GL11" not in src:
                findings.append(
                    CoreFinding(
                        "contracts.invalid_opt_in_probe",
                        rel,
                        f"{name} is listed in OPT_IN_GL_PROBES but does not appear to be a GL probe",
                    )
                )
            continue
        findings.append(
            CoreFinding(
                "contracts.orphan_test",
                rel,
                f"{name} is neither wired to build.gradle.kts/dependencies.gradle nor invoked by a wired runner",
            )
        )

    # 3. Keep the developer setup usable without the retired distribution branch.
    findings.extend(_verify_documentation(repo))

    # 4. Shared api/** client-free boundary
    api_root = repo / "src" / "main" / "java" / "com" / "miaokatze" / "miaokatzecore" / "api"
    if api_root.is_dir():
        for fp in sorted(api_root.rglob("*.java")):
            src = fp.read_text(encoding="utf-8", errors="replace")
            m = CLIENT_IMPORT_RE.search(src)
            if m:
                rel = fp.relative_to(repo).as_posix()
                findings.append(
                    CoreFinding(
                        "api.client_import",
                        rel,
                        f"Shared api class imports client/GL package: {m.group(1)}",
                    )
                )

    return findings


def _find_codegt_tools(repo: Path) -> Path | None:
    for parent in repo.parents:
        candidate = parent / "tools" / "mod_lint.py"
        if candidate.is_file():
            return candidate
    return None


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Verify MIAOKATZE-Core contract wiring and API boundaries")
    parser.add_argument("--repo", default=str(Path(__file__).resolve().parents[1]), help="MIAOKATZE-Core root")
    parser.add_argument("--with-mod-lint", action="store_true", help="Also invoke sibling CodeGT tools/mod_lint.py")
    args = parser.parse_args(argv)

    repo = Path(args.repo).resolve()
    findings = verify_core_repo(repo)
    if findings:
        for f in findings:
            print(f"[ERROR] {f.rule} {f.path}: {f.message}", file=sys.stderr)
        return 1

    if args.with_mod_lint:
        mod_lint = _find_codegt_tools(repo)
        if mod_lint is None:
            print("[ERROR] --with-mod-lint requested, but sibling CodeGT tools/mod_lint.py was not found", file=sys.stderr)
            return 2
        proc = subprocess.run(
            [sys.executable, "-B", "-X", "utf8", str(mod_lint), "--repo", str(repo), "--check-api-no-client", "--check-lang-copy"]
        )
        if proc.returncode != 0:
            return proc.returncode
    print("CORE_CONTRACTS_VERIFIER_OK")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
