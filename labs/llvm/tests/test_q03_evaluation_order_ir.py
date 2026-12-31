"""Q03 테스트 껍데기 (C §6.5 + LLVM IR). 시작할 때 pytestmark 줄을 지운다. 본문은 직접 작성한다.

도구: ir("q03/evaluation_order.c"), clang_warnings("q03/evaluation_order.c", "-Wunsequenced")
"""

import pytest

pytestmark = pytest.mark.skip(reason="Q03을 시작할 때 이 줄을 지운다")


def test_q03_unsequenced_modification_warns(clang_warnings):
    # i = i++ + 1 은 C 에서 무엇인가? clang 은 어떤 경고를 내나?
    pytest.fail("TODO(Q03) 직접 작성")


def test_q03_clang_picks_an_order_for_plus(ir):
    # plus() 의 IR 에서 call @f 와 call @g 의 순서를 관찰한다. 이 순서는 C 표준이 보장하는가?
    pytest.fail("TODO(Q03) 직접 작성")


def test_q03_logical_and_is_sequenced(ir):
    # both() 의 IR 에서 g 호출은 조건 분기(br) 뒤에만 있다. 왜 && 는 순서가 보장되나?
    pytest.fail("TODO(Q03) 직접 작성")
