---
type: tool
tags: [tool, editor, ideavim]
---
# study Neovim의 부분집합으로 IdeaVim 쓰기

> [[00-START-HERE|Home]] · [[Q00-start-here|Q00 준비와 IDE]] · [[Q02-same-addition-three-execution-paths|Q02 같은 덧셈, 세 실행 경로]] · [[Q03-evaluation-order|Q03 평가 순서]]

목표는 IdeaVim의 키와 동작을 `study`가 여는 Neovim에서 이미 쓰는 편집 흐름의 **부분집합**으로 유지하는 것입니다. 현재 확인한 Neovim은 `~/.config/nvim` 설정을 불러오며, LazyVim 계열 사용자 매핑을 사용합니다. 이 설정은 사용자별이므로 Neovim 플러그인이나 설정이 바뀌면 아래 대응표도 다시 확인해야 합니다.

## 확인된 공통 키

| study Neovim 키 | Neovim에서 확인한 동작 | IdeaVim 대응 |
|---|---|---|
| `<Space>e`, `<Space>fe` | Snacks 파일 탐색기 열기 | IntelliJ의 Project 도구 창. 목적은 비슷하지만 탐색기 구현과 루트 선택 방식은 같지 않음 |
| `<Space>ff` | 루트에서 파일 찾기 | `GotoFile` |
| `<Space>fr` | 최근 항목 | `RecentFiles` |
| `<Space>/` | 루트에서 텍스트 검색 | `FindInPath` |
| `[d`, `]d` | 현재 버퍼의 이전/다음 진단으로 이동 | 이전/다음 IDE 오류 이동. 진단 범위가 완전히 같다고 보장하지 않음 |
| `[b`, `]b` | 이전/다음 버퍼 | 이전/다음 IntelliJ 편집기 탭 |
| `gc`, `gcc` | 주석 토글 | IdeaVim `commentary` |
| `za`, `zo`, `zc`, `zR`, `zM` | Vim 접기 명령 | 같은 키를 IntelliJ 코드 접기 모델에 연결 |

`~/.ideavimrc`에는 위 대응과 표준 Vim 편집 명령만 둡니다. `gr`을 사용처 검색으로 바꾸거나 `<C-h/j/k/l>`을 창 이동으로 바꾸면 Neovim/IdeaVim 간 의미가 어긋날 수 있어 제거했습니다. 분할 창 이동은 Vim 기본 조합인 `<C-w>h/j/k/l`을 사용하고, `<C-l>`은 study Neovim에서 화면/검색 상태 정리 기능이므로 창 이동 키로 덮어쓰지 않습니다.

## IdeaVim 켜기와 설정 다시 읽기

1. IntelliJ의 Settings/Preferences → Plugins에서 **IdeaVim**이 설치되어 활성화되어 있는지 확인합니다.
2. `~/.ideavimrc`는 이 저장소 파일이 아니라 개인 홈 디렉터리 설정입니다. 편집기에서 `:source ~/.ideavimrc`를 실행하면 수정한 설정을 다시 읽습니다.
3. 먼저 임시 텍스트 버퍼에서 `Esc`, `i`, `h/j/k/l`, `<Space>ff`, `[b`를 확인합니다. 예상한 Vim 키가 IDE 동작을 실행하면 실험 코드에서 반복하지 말고, IdeaVim 플러그인과 키맵 충돌을 확인합니다.

IdeaVim 실제 GUI 동작은 여기서 자동 검증하지 않았습니다. IDE 업데이트나 각 IDE의 Project 도구 창·진단 모델에 따라 위의 대응 액션이 다르게 느껴질 수 있으니, 문제가 있으면 해당 매핑을 지우고 Neovim과 똑같은 Vim 기본 동작을 우선하세요.

## 안내를 작업 옆에 계속 두기

1. IntelliJ의 Project 도구 창에서 `notes/50-tools/tool-ideavim.md`를 찾습니다.
2. 파일을 우클릭해 **Open in Right Split**을 고릅니다. 선택한 파일에서 `Shift+Enter`를 눌러도 오른쪽 분할로 열 수 있습니다.
3. 오른쪽 편집기 탭을 우클릭해 **Pin Tab**을 선택합니다. 탭이 닫히거나 탭 제한으로 교체되는 것을 막는 데 도움이 됩니다. 탭을 다른 분할로 드래그하지 않고 오른쪽에 둡니다.
4. 실험 카드나 따라 칠 파일은 왼쪽 편집기에 엽니다. IdeaVim Normal mode에서 `<C-w>h`와 `<C-w>l`을 사용하면 왼쪽·오른쪽 편집기 분할로 포커스를 옮깁니다. 키가 처리되지 않으면 원하는 편집기 영역을 마우스로 선택합니다.

탭 고정은 탭이 자동으로 닫히는 것을 줄이는 기능이지, 오른쪽 분할이 사라진 경우 그 분할을 자동 복구하는 기능은 아닙니다. 분할이 없어지면 Project 도구 창에서 안내 파일을 다시 **Open in Right Split**으로 엽니다. Markdown 미리보기는 문서 내용을 읽기 쉽게 보여 주는 보기 모드이고, 오른쪽 편집기 분할은 안내와 작업 파일을 나란히 배치하는 기능입니다. 필요하면 오른쪽 분할 안에서 미리보기를 켜되, 편집 공간이 좁아지면 편집기 보기로 돌아옵니다.

## 공통 Vim 편집과 Drew Neil의 Dot Formula

- `i`, `a`, `o`: 입력 모드에 들어가는 기본 Vim 명령입니다. `Esc`로 Normal mode로 돌아옵니다.
- `h`, `j`, `k`, `l`, `w`, `b`: 문자와 단어 단위 이동입니다.
- `/이름`, `n`, `N`: 검색과 다음/이전 일치 항목 이동입니다.
- `f,`, `;`: 현재 줄에서 쉼표를 찾고 같은 방향으로 반복합니다.
- `ciw`, `caw`, `ci(`, `ca(`: operator와 text object로 변경 범위를 표현합니다.
- `.`: 직전 변경을 반복합니다. *Practical Vim*의 Dot Formula처럼 변경을 한 번 구성하고, 다음 대상으로 이동한 뒤 반복해 보세요.

임시 버퍼에서 `one two three`를 입력하고 `ciw`로 단어 하나를 바꾼 다음 `w`와 `.`을 시험할 수 있습니다. 먼저 관찰하고, 퀘스트의 예측 빈칸은 편집 반복과 별개로 실행 전에 직접 정합니다.

## 퀘스트 흐름과 범위

1. IntelliJ에서 실험 카드에 적힌 경로를 열고 코드를 직접 입력합니다. macOS에서는 `⌘S`로 저장합니다.
2. Q02의 예측을 적은 뒤 저장소 루트 터미널에서 기존 실습 명령을 실행합니다.

```bash
make q Q=02
make javap C=journey.q02.Add
make dis F=labs/cpython/q02/add.py
make ir F=labs/llvm/q02/add.c
```

`make q`는 기존 JVM·CPython·LLVM 실습을 위한 명령입니다. PostgreSQL Q14와 Valkey Q15는 격리 서버에서 SQL/CLI를 직접 관찰하며 `make q` 대상이 아닙니다. IdeaVim은 편집 방식이고 IntelliJ AI 채팅은 튜터이므로, 결과보다 자신의 예측과 근거를 먼저 적습니다.

## 현재 설정 빠른 참조

리더키는 `<Space>`입니다. 예를 들어 `<Space>ff`는 Space를 누른 뒤 놓고 `f`, `f`를 차례로 입력합니다.

| 키 | 동작 |
|---|---|
| `<Space>e`, `<Space>fe` | IntelliJ Project 도구 창 열기 |
| `<Space>ff` | 파일 찾기 (`GotoFile`) |
| `<Space>fr` | 최근 파일 (`RecentFiles`) |
| `<Space>/` | 전체 텍스트 검색 (`FindInPath`) |
| `[d`, `]d` | 이전/다음 IDE 오류로 이동 |
| `[b`, `]b` | 이전/다음 편집기 탭으로 이동 |
| `gc`, `gcc` | 주석 토글 (`commentary`) |
| `za`, `zo`, `zc`, `zR`, `zM` | 코드 영역 접기/펼치기 |
| `<C-w>h`, `<C-w>l` | 왼쪽/오른쪽 편집기 분할로 이동 |

`<C-w>h`는 Ctrl과 `w`를 함께 누른 뒤 `h`를 입력하는 Vim 명령입니다. 이 설정은 IntelliJ의 모든 창·도구창·기능에 Vim 키를 붙이지 않습니다. 특히 터미널과 Project 도구 창 안에서의 이동 키는 별도 매핑하지 않았으므로, 동작을 가정하지 말고 IDE 키맵이나 마우스를 사용합니다. IdeaVim이 처리하는 키와 IDE 키맵이 충돌하면 IntelliJ Settings/Preferences → Keymap에서 액션을 찾아 대체 키를 확인합니다.

## 참고 자료

- Drew Neil, [*Practical Vim, Second Edition*](https://pragprog.com/titles/dnvim2/practical-vim-second-edition/) 및 공개 자료 [The Vim Way](https://media.pragprog.com/titles/dnvim2/vim.pdf).
- JetBrains, [IdeaVim 프로젝트](https://github.com/JetBrains/ideavim).
- JetBrains, [Editor basics: Split screen](https://www.jetbrains.com/help/idea/using-code-editor.html) 및 [Editor tabs: Pin or unpin a tab](https://www.jetbrains.com/help/idea/editor-basics.html).
- LazyVim, [Keymaps](https://www.lazyvim.org/keymaps); 실제 개인 설정의 키 동작은 이 문서를 기준으로 단정하지 않고 현재 로드된 설정에서 확인했습니다.