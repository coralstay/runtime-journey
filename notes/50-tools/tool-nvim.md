---
type: tool
tags: [tool, editor, nvim]
---
# Neovim 편집 치트시트

> [[00-START-HERE|Home]] · [[Q00-start-here|Q00 준비와 IDE]] · [[Q02-same-addition-three-execution-paths|Q02 같은 덧셈, 세 실행 경로]]

IntelliJ 안에서 IdeaVim을 쓰는 학습자는 별도 Neovim 실행이 필요하지 않습니다. 그 흐름은 [[tool-ideavim]]을 참고하세요.

IntelliJ가 기본 편집기이고 Neovim은 선택지입니다. 이 안내는 코드를 직접 입력하고 저장소의 기존 명령으로 확인하는 데 필요한 기본 조작만 다룹니다. 사용자 설정에 따라 키가 달라질 수 있으므로, 아래는 기본 키 기준입니다.

## 모드와 저장

- `i`: 커서 앞에서 입력 모드로 들어갑니다. `a`는 커서 뒤, `o`는 다음 줄에서 입력을 시작합니다.
- `Esc`: 입력 모드에서 일반 모드로 돌아갑니다. 이동과 반복 명령은 일반 모드에서 사용합니다.
- `:w`: 저장, `:q`: 종료, `:wq`: 저장하고 종료합니다. `:help`는 도움말을 엽니다.
- `:help usr_02.txt`는 첫 단계 사용법, `:help repeat.txt`는 반복 명령, `:help motion.txt`는 이동과 text object를 찾을 때 출발점입니다.

## Drew Neil식 반복 편집: 한 번 바꾸고 `.`

Drew Neil의 *Practical Vim*에서 널리 알려진 편집 습관은 한 번의 변경을 잘 정의한 뒤, 커서만 옮겨 `.`으로 그 변경을 반복하는 것입니다. `.`은 일반 모드에서 직전 변경을 반복합니다. 반복할 대상의 모양이 다르면 결과도 달라질 수 있으니, 먼저 격리된 예제 줄에서 연습합니다.

예를 들어 연습용 버퍼에 `one two three`를 직접 입력한 뒤:

1. `one` 위에 커서를 두고 `ciw`를 누릅니다. `ciw`는 커서 아래 단어를 바꾸기 시작합니다.
2. 임의의 새 단어를 입력하고 `Esc`로 일반 모드로 돌아옵니다.
3. `w`로 다음 단어로 이동한 뒤 `.`을 눌러 같은 변경을 반복해 봅니다.

이 예시는 편집 동작을 익히기 위한 별도 텍스트이며 실험 카드의 예측값이 아닙니다. 코드는 카드에서 직접 타이핑하고, `.`이 어떤 변경을 반복하는지 먼저 실험용 줄에서 확인합니다.

## 이동, 검색, text object

- `w` / `b`: 다음 단어 / 이전 단어 쪽으로 이동합니다.
- `/이름` 후 `Enter`: 앞으로 검색합니다. `n`은 다음 일치, `N`은 반대 방향 일치로 이동합니다.
- `f,`: 현재 줄에서 다음 쉼표로 이동하고, `;`는 그 찾기를 같은 방향으로 반복합니다.
- `ciw`: 단어 내부를 바꾸고, `caw`: 단어 단위 전체를 바꿉니다.
- `ci(`: 괄호 안쪽을 바꾸고, `ca(`: 괄호를 포함해 바꾸기 시작합니다. `i`는 안쪽, `a`는 둘러싼 구분자까지 포함하는 text object입니다.

명령은 먼저 일반 모드에서 입력합니다. 검색이나 이동은 커서 위치를 바꾸고, `c`와 text object는 편집 범위를 정합니다. 실제 코드에서 여러 번 반복할지는 변경을 한 번 확인한 뒤 결정하세요.

## Q02 파일을 Neovim으로 편집하고 실행하기

저장소 루트에서 실행합니다. 카드에 적힌 경로를 그대로 사용합니다. 새 파일의 부모 디렉터리가 없다면 아래처럼 필요한 경로를 만든 뒤 파일을 엽니다.

```bash
cd ~/Projects-jetbrain/runtime-journey
mkdir -p labs/jvm/src/main/java/journey/q02 labs/jvm/src/test/java/journey/q02
mkdir -p labs/cpython/q02 labs/cpython/tests
mkdir -p labs/llvm/q02 labs/llvm/tests
nvim labs/jvm/src/main/java/journey/q02/Add.java
```

Q02의 코드·테스트 경로는 다음과 같습니다. 카드의 각 코드 블록을 해당 파일에 직접 입력하고 `:w`로 저장합니다.

- JVM: `labs/jvm/src/main/java/journey/q02/Add.java`, `labs/jvm/src/test/java/journey/q02/AddTest.java`
- CPython: `labs/cpython/q02/add.py`, `labs/cpython/tests/test_q02_add.py`
- C → LLVM: `labs/llvm/q02/add.c`, `labs/llvm/tests/test_q02_add_ir.py`

카드의 파일별 코드를 입력하고 저장한 다음, 저장소 루트 터미널에서 기존 명령을 실행합니다.

```bash
make q Q=02
make javap C=journey.q02.Add
make dis F=labs/cpython/q02/add.py
make ir F=labs/llvm/q02/add.c
```

테스트의 `___`는 자기 예측으로 채우는 자리입니다. 이 안내는 답을 대신 채우지 않습니다. 경로나 명령에서 막히면 Q02 카드와 [[reading-first-experiment-cards|처음 실험 카드의 표기와 코드 읽기]]를 먼저 확인하세요.

## 튜터와 책 자료

Neovim은 편집기이며 이 저장소의 AI 튜터 규칙을 자동으로 불러오지 않습니다. 예측을 먼저 묻는 튜터 흐름은 Q00에 따라 IntelliJ AI 채팅에서 확인합니다.

이번 확인에서는 Google Drive의 책 자료를 열 수 없었고, 별도로 확인된 로컬 PDF도 텍스트를 추출할 수 없어 책의 목차나 특정 쪽을 대조하지 못했습니다. 따라서 아래 공개 소개와 Neovim 도움말만 출처로 삼았으며, 책 내용을 인용하거나 특정 장의 내용을 재현하지 않습니다.

- Drew Neil, [*Practical Vim, Second Edition* 소개](https://pragprog.com/titles/dnvim2/practical-vim-second-edition/) 및 공개 발췌 [The Vim Way](https://media.pragprog.com/titles/dnvim2/vim.pdf)
- Neovim, [사용자 설명서](https://neovim.io/doc/user/) 및 내장 도움말 `:help repeat.txt`, `:help motion.txt`