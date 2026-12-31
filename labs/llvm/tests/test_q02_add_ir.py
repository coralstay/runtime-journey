"""Q02 테스트 껍데기. 시작할 때 pytestmark 줄을 지운다. 본문은 직접 작성한다.

도구: ir 픽스처. ir("q02/add.c", "-O2") 는 IR 문자열을 돌려준다 (conftest.py 참고).
"""

import pytest

pytestmark = pytest.mark.skip(reason="Q02를 시작할 때 이 줄을 지운다")


def test_q02_ir_has_add_nsw(ir):
    # LangRef "add Instruction": C 의 int 덧셈은 IR 에서 `add nsw i32` 가 된다. nsw 는 무슨 뜻일까?
    pytest.fail("TODO(Q02) 직접 작성")


def test_q02_O0_uses_memory_O2_does_not(ir):
    # -O0 IR 에는 alloca/store/load 가 있고, -O2 IR 의 add 함수에는 없다.
    pytest.fail("TODO(Q02) 직접 작성")
