"""도구: C 파일을 clang 으로 LLVM IR 로 바꿔 문자열로 돌려준다.

테스트에서 픽스처로 쓴다.

    def test_예시(ir):
        text = ir("q02/add.c", "-O2")         # labs/llvm/q02/add.c → IR 문자열
        assert "찾을 문자열" in text

    def test_경고(clang_warnings):
        err = clang_warnings("q03/evaluation_order.c", "-Wunsequenced")

    def test_실행(run_c):
        out = run_c(["q03/order_main.c", "q03/evaluation_order.c"], "-O2")   # 함께 컴파일해 실행한 표준 출력

LLVM 위치는 환경 변수 LLVM_BIN (기본 /opt/homebrew/opt/llvm/bin)이다. 그 위치에 clang이 없으면 PATH의 clang을 쓰고, 둘 다 없을 때만 LLVM 테스트를 건너뛴다.
"""

import os
import shutil
import subprocess
from pathlib import Path

import pytest

LAB = Path(__file__).resolve().parent.parent
LLVM_BIN = Path(os.environ.get("LLVM_BIN", "/opt/homebrew/opt/llvm/bin"))
CLANG = LLVM_BIN / "clang"
if not CLANG.is_file() or not os.access(CLANG, os.X_OK):
    CLANG = shutil.which("clang")


def pytest_collection_modifyitems(items):
    for item in items:
        if Path(str(item.fspath)).is_relative_to(LAB):
            item.add_marker(pytest.mark.llvm)


@pytest.fixture
def ir():
    if CLANG is None:
        pytest.skip(f"clang 없음: {LLVM_BIN}/clang 및 PATH")

    def emit(c_file: str, opt_level: str = "-O0", *extra: str) -> str:
        cmd = [str(CLANG), "-S", "-emit-llvm", opt_level, "-fno-discard-value-names", *extra,
               str(LAB / c_file), "-o", "-"]
        return subprocess.run(cmd, check=True, capture_output=True, text=True).stdout

    return emit


@pytest.fixture
def clang_warnings():
    if CLANG is None:
        pytest.skip(f"clang 없음: {LLVM_BIN}/clang 및 PATH")

    def warn(c_file: str, *flags: str) -> str:
        cmd = [str(CLANG), "-fsyntax-only", *flags, str(LAB / c_file)]
        return subprocess.run(cmd, check=True, capture_output=True, text=True).stderr

    return warn


@pytest.fixture
def run_c(tmp_path):
    if CLANG is None:
        pytest.skip(f"clang 없음: {LLVM_BIN}/clang 및 PATH")

    def run(c_files: str | list[str], *flags: str) -> str:
        files = [c_files] if isinstance(c_files, str) else list(c_files)
        exe = tmp_path / Path(files[0]).stem
        subprocess.run([str(CLANG), *flags, *(str(LAB / f) for f in files), "-o", str(exe)],
                       check=True, capture_output=True, text=True)
        return subprocess.run([str(exe)], check=True, capture_output=True, text=True).stdout

    return run
