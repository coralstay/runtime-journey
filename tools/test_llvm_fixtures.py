"""LLVM fixture 도구 선택과 명령 실패의 회귀 테스트."""

import importlib.util
import shutil
import subprocess
from pathlib import Path

import pytest


CONFTST = Path(__file__).resolve().parents[1] / "labs/llvm/tests/conftest.py"


def load_fixtures(monkeypatch, llvm_bin):
    monkeypatch.setenv("LLVM_BIN", str(llvm_bin))
    spec = importlib.util.spec_from_file_location("llvm_test_conftest", CONFTST)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def test_fallback_executes_all_fixtures(monkeypatch, tmp_path):
    clang = shutil.which("clang")
    if clang is None:
        pytest.skip("PATH에 clang 없음")
    module = load_fixtures(monkeypatch, tmp_path / "missing")
    assert module.CLANG == clang
    module.LAB = tmp_path
    (tmp_path / "sample.c").write_text("int main(void) { return 0; }\n")

    assert "define" in module.ir.__wrapped__()("sample.c")
    assert isinstance(module.clang_warnings.__wrapped__()("sample.c"), str)
    assert module.run_c.__wrapped__(tmp_path)("sample.c") == ""
    with pytest.raises(subprocess.CalledProcessError):
        module.clang_warnings.__wrapped__()("missing.c")


def test_missing_clang_skips_all_fixtures(monkeypatch, tmp_path):
    monkeypatch.setenv("PATH", "")
    module = load_fixtures(monkeypatch, tmp_path / "missing")
    assert module.CLANG is None
    for fixture, args in ((module.ir, ()), (module.clang_warnings, ()), (module.run_c, (tmp_path,))):
        with pytest.raises(pytest.skip.Exception):
            fixture.__wrapped__(*args)


def test_configured_clang_takes_precedence(monkeypatch, tmp_path):
    clang = shutil.which("clang")
    if clang is None:
        pytest.skip("PATH에 clang 없음")
    configured = tmp_path / "clang"
    configured.symlink_to(clang)
    module = load_fixtures(monkeypatch, tmp_path)
    assert module.CLANG == configured


def test_non_executable_config_uses_path(monkeypatch, tmp_path):
    clang = shutil.which("clang")
    if clang is None:
        pytest.skip("PATH에 clang 없음")
    configured = tmp_path / "clang"
    configured.write_text("not executable\n")
    configured.chmod(0o644)
    module = load_fixtures(monkeypatch, tmp_path)
    assert module.CLANG == clang