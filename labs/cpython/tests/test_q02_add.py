"""Q02 테스트 껍데기. 시작할 때 pytestmark 줄을 지운다. 본문은 직접 작성한다.

도구: support.bytecode.instructions(func), opnames(func)
"""

import pytest

pytestmark = pytest.mark.skip(reason="Q02를 시작할 때 이 줄을 지운다")


def test_q02_adds_two_ints():
    # from q02.add import add
    pytest.fail("TODO(Q02) 직접 작성")


def test_q02_bytecode_uses_binary_op_plus():
    # dis 로 본 명령 중에 opname 이 BINARY_OP 이고 argrepr 가 '+' 인 것이 있다.
    pytest.fail("TODO(Q02) 직접 작성")


def test_q02_int_does_not_overflow():
    # PyRef 3.2: int 는 크기 제한이 없다. add(2**31 - 1, 1) == 2**31 이고 음수가 되지 않는다.
    pytest.fail("TODO(Q02) 직접 작성")
