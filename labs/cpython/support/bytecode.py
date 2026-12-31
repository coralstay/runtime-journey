"""도구: 함수의 바이트코드 명령 이름을 읽는다. `python -m dis` 가 보여 주는 것과 같다.

    opnames(add)          # ['RESUME', 'LOAD_FAST_BORROW_LOAD_FAST_BORROW', 'BINARY_OP', 'RETURN_VALUE']
    instructions(add)     # dis.Instruction 목록 (opname, argrepr, ... 를 볼 수 있다)
"""

import dis


def instructions(func) -> list[dis.Instruction]:
    return list(dis.get_instructions(func))


def opnames(func) -> list[str]:
    return [i.opname for i in instructions(func)]
