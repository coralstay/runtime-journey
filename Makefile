# runtime-journey Makefile
#
# 이 파일은 저장소의 "입구"이자 Q01(빌드 도구)의 교재다. 처음 보면 위에서부터 천천히 읽어 보자.
#   make            → 사용할 수 있는 명령 목록 (help)
#   make doctor     → 필요한 도구가 다 있는지 확인
#   make check      → 전부 확인 (JVM · Python · LLVM 테스트 + 노트 + AI 규칙)
#   make q Q=03     → 실험 카드 하나. 실행 오류와 테스트 미수집을 먼저 구분한 뒤 값을 판정
#
# 읽는 법
#   대상(target): 전제(prerequisite)
#   <TAB>명령(recipe)
#   - 명령 줄은 반드시 탭으로 시작한다. 스페이스면 "missing separator" 오류.
#   - .PHONY 는 "파일 이름이 아닌 대상"이라는 표시. 같은 이름의 파일이 있어도 항상 실행된다.
#   - ?= 는 "밖에서 주지 않았을 때의 기본값". 예: make ir O=-O2

# ---------------------------------------------------------------- 변수
LLVM_BIN ?= /opt/homebrew/opt/llvm/bin
CLANG    := $(LLVM_BIN)/clang
OPT      := $(LLVM_BIN)/opt
O        ?= -O0
GRADLE   := ./gradlew --console=plain -q
PYTEST   := uv run pytest
# pytest 는 모은 테스트가 0개면 종료 코드 5 를 낸다. 빈 테스트 묶음을 허용하지만, 성공했다고 실험 검증이 된 것은 아니다.
NO_TESTS_OK := || [ $$? -eq 5 ]

.DEFAULT_GOAL := help

# ---------------------------------------------------------------- 안내
.PHONY: help
help: ## 명령 목록을 보여 준다
	@echo "사용법: make <대상> [변수=값]"
	@echo
	@grep -E '^[a-zA-Z0-9_.-]+:.*## ' $(MAKEFILE_LIST) | awk 'BEGIN{FS=":.*## "}{printf "  \033[36m%-12s\033[0m %s\n", $$1, $$2}'
	@echo
	@echo "예: make q Q=03   |   make ir F=labs/llvm/q02/add.c O=-O2   |   make javap C=journey.q02.Add"

.PHONY: doctor
doctor: ## 필요한 도구와 버전을 확인한다
	@echo "== JDK";    java -version 2>&1 | head -1
	@echo "== Gradle"; $(GRADLE) --version | grep -E '^Gradle'
	@echo "== uv";     uv --version
	@echo "== Python"; uv run python --version
	@echo "== LLVM";   $(CLANG) --version | head -1; $(OPT) --version | grep -i version | head -1
	@echo "== make";   $(MAKE) --version | head -1
	@echo "== cmake";  cmake --version | head -1 || echo "(없음: Q 후반에 필요)"
	@echo "모두 나왔으면 준비 완료"

.PHONY: setup
setup: ## 처음 한 번: Python 가상환경을 만들고 Gradle을 내려받는다
	uv sync
	$(GRADLE) :jvm:classes

# ---------------------------------------------------------------- 테스트
.PHONY: test test-jvm test-py test-llvm test-build
test: test-jvm test-py ## 모든 실습 테스트 (JVM + Python/LLVM/빌드)

test-jvm: ## JVM 실습 테스트 (Gradle)
	$(GRADLE) :jvm:test

test-py: ## Python · LLVM · 빌드 도구 실습 테스트 (pytest)
	LLVM_BIN=$(LLVM_BIN) $(PYTEST) $(NO_TESTS_OK)

test-llvm: ## LLVM 실습 테스트만
	LLVM_BIN=$(LLVM_BIN) $(PYTEST) labs/llvm/tests $(NO_TESTS_OK)

test-build: ## 빌드 도구 실습 테스트만
	$(PYTEST) labs/build/tests $(NO_TESTS_OK)

.PHONY: q
q: ## 실험 카드 하나의 테스트를 JVM·Python·C/LLVM 경로에서 돌린다 (예: make q Q=03)
	@test -n "$(Q)" || (echo "Q=번호 를 주세요. 예: make q Q=03"; exit 2)
	@# 한 경로가 실패해도 다른 경로를 실행한다. 오류 종류와 수집된 테스트 수를 확인한다.
	@status=0; \
	  $(GRADLE) :jvm:test --tests 'journey.q$(Q).*' || status=1; \
	  LLVM_BIN=$(LLVM_BIN) $(PYTEST) -k 'q$(Q)' $(NO_TESTS_OK) || status=1; \
	  exit $$status

.PHONY: blanks
blanks: ## 예측을 아직 채우지 않은 빈칸(___)을 찾는다
	@grep -rnI --include='*.java' --include='*.py' --include='*.c' --include='*.kts' --include='Makefile' '___' labs || echo "빈칸 없음"

# ---------------------------------------------------------------- 관찰 도구 (런타임 명령 연습)
.PHONY: javap dis ir
javap: ## JVM 바이트코드 보기 (예: make javap C=journey.q02.Add)
	@test -n "$(C)" || (echo "C=클래스이름 을 주세요"; exit 2)
	$(GRADLE) :jvm:classes
	javap -c -p -cp labs/jvm/build/classes/java/main $(C)

dis: ## CPython 바이트코드 보기 (예: make dis F=labs/cpython/q02/add.py)
	@test -n "$(F)" || (echo "F=파일경로 를 주세요"; exit 2)
	uv run python -m dis $(F)

ir: ## C 를 LLVM IR 로 바꿔 보기 (예: make ir F=labs/llvm/q02/add.c O=-O2)
	@test -n "$(F)" || (echo "F=파일경로 를 주세요"; exit 2)
	@mkdir -p labs/llvm/out
	$(CLANG) -S -emit-llvm $(O) -fno-discard-value-names $(F) -o labs/llvm/out/$(notdir $(F:.c=))$(O).ll
	@cat labs/llvm/out/$(notdir $(F:.c=))$(O).ll

# 패턴 규칙: "labs/llvm/out/X.ll 이 필요하면 labs/llvm/X.c 로 만든다".
# make labs/llvm/out/q02/add.ll 을 두 번 실행해 보자. 두 번째는 "up to date" 다. (Q01)
labs/llvm/out/%.ll: labs/llvm/%.c
	@mkdir -p $(dir $@)
	$(CLANG) -S -emit-llvm $(O) -fno-discard-value-names $< -o $@

# ---------------------------------------------------------------- 노트와 AI 규칙
.PHONY: notes ai-rules ai-rules-check
notes: ## 노트 점검 (깨진 링크, 고아 zettel, 빈 Summary, 지도 누락) + 진행률
	java tools/CheckNotes.java notes

ai-rules: ## AGENTS.md 를 IDE AI 규칙 파일로 복사한다 (AGENTS.md 를 고친 뒤 실행)
	@mkdir -p .aiassistant/rules .junie
	cp AGENTS.md .aiassistant/rules/tutor.md
	cp AGENTS.md .junie/guidelines.md

ai-rules-check:
	@cmp -s AGENTS.md .aiassistant/rules/tutor.md && cmp -s AGENTS.md .junie/guidelines.md \
	  || (echo "AI 규칙 파일이 AGENTS.md 와 다릅니다. make ai-rules 를 실행하세요"; exit 1)

# ---------------------------------------------------------------- 모두
.PHONY: check clean
check: test notes ai-rules-check ## 전부 확인 (커밋 전에)
	@echo
	@echo "== 예측 빈칸"
	@$(MAKE) -s blanks

clean: ## 산출물 지우기
	$(GRADLE) clean
	rm -rf labs/llvm/out labs/build/make/out labs/build/gradle/build .pytest_cache
