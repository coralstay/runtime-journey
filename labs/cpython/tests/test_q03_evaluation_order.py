"""Q03 테스트 껍데기 (PyRef §6.16 Evaluation order). 시작할 때 pytestmark 줄을 지운다. 본문은 직접 작성한다.

도구: support.trace.Trace, support.bytecode.instructions
"""

import pytest

pytestmark = pytest.mark.skip(reason="Q03을 시작할 때 이 줄을 지운다")


def test_q03_binary_operands_left_to_right():
    # a() + b() * c() 의 호출 순서. Java 와 같을까?
    pytest.fail("TODO(Q03) 직접 작성")


def test_q03_assignment_evaluates_right_side_first():
    # arr()[i()] = f() 의 순서. PyRef 6.16 "while evaluating an assignment, the right-hand side is evaluated before the left-hand side"
    pytest.fail("TODO(Q03) 직접 작성")


def test_q03_dict_comprehension_key_before_value():
    # {k(x): v(x) for x in [1]} 에서 k 와 v 중 무엇이 먼저인가? PyRef 6.2.7 "Changed in version 3.8" 을 찾아 읽는다.
    pytest.fail("TODO(Q03) 직접 작성")


def test_q03_call_arguments_left_to_right():
    pytest.fail("TODO(Q03) 직접 작성")


def test_q03_chained_comparison_evaluates_middle_once():
    # PyRef 6.10: a() < b() < c() 에서 b() 는 몇 번 호출되나?
    pytest.fail("TODO(Q03) 직접 작성")


def test_q03_bytecode_stores_after_right_side():
    # 대입 함수의 바이트코드에서 STORE_SUBSCR 는 f() 호출(CALL) 뒤에 있나, 앞에 있나?
    pytest.fail("TODO(Q03) 직접 작성")
