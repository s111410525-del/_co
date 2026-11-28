# Jack 語言編譯器實作報告

本報告記錄 Nand2Tetris 第九、十、十一週 Jack 語言編譯器的製作過程。三個資料夾分别負責詞法分析、語法分析與 VM 程式碼生成，並在各測試資料夾輸出可直接給 VM Emulator 執行的 `.vm` 檔案。

## 一、專案結構

| 資料夾 | 階段 | 主要檔案 | 輸出 |
|---|---|---|---|
| `09/` | Jack Tokenizer | `JackTokenizer.java`、`TokenizerMain.java`、`run.bat` | `<Name>T.xml`、`<Name>.vm` |
| `10/` | Syntax Analyzer | `JackTokenizer.java`、`CompilationEngine.java`、`JackAnalyzer.java`、`run.bat` | `<Name>.xml`、`<Name>.vm` |
| `11/` | Jack Compiler | `JackTokenizer.java`、`SymbolTable.java`、`VMWriter.java`、`CompilationEngine.java`、`JackCompiler.java`、`run.bat` | `<Name>.vm` |

測試資料包含 `Average`、`ComplexArrays`、`ConvertToBin`、`HelloWorld`、`Fraction`、`List`、`Pong`、`Seven`、`Square` 等官方範例。09 與 10 的 `.vm` 是使用 11 的編譯器額外產生，方便直接與 08 的資料夾配置對照。

## 二、製作過程

### 步驟 1：完成 Tokenizer（09）

先將原始碼中的 `//` 單行註解與 `/* ... */` 區塊註解移除，但保留字串中的符號，避免把 `"//"` 或 `"/*"` 當成註解。接著用一字元掃描器把內容切成五種 token：

- `keyword`：如 `class`、`function`、`let`、`return`
- `symbol`：如 `{`、`}`、`(`、`)`、`+`、`<`
- `integerConstant`：十進位整數
- `stringConstant`：引號內的字串，輸出時不含引號
- `identifier`：變數、類別與副程式名稱

XML 輸出時將 `<`、`>`、`&` 跳脫為 `&lt;`、`&gt;`、`&amp;`。`TokenizerMain` 接受單一 `.jack` 檔或整個資料夾，並在相同位置產生 `<Name>T.xml`。

### 步驟 2：完成 XML 語法分析器（10）

以遞迴下降分析法實作 Jack 文法。每個文法規則對應一個 `compileXxx()` 方法，例如 `compileClass()`、`compileSubroutine()`、`compileStatements()`、`compileExpression()`、`compileTerm()`。

分析器以兩空格為縮排單位，依照官方格式輸出 `<class>`、`<subroutineDec>`、`<statements>`、`<expressionList>` 等巢狀標籤。除錯時最重要的修正，是將「目前 token」視為尚未消耗的 token：每次 `expectXxx()` 先輸出目前 token，再前進到下一個，因此所有分支判斷都改用目前 token，而非下一個 token。

完成後以 `10/` 內官方提供的 `Main.xml`、`Square.xml`、`SquareGame.xml`、`MainT.xml` 等比對，輸出結果全部一致。

### 步驟 3：完成 VM 程式碼生成器（11）

在既有語法分析架構上加入兩個輔助模組：

- `SymbolTable`：分別記錄 class 層級的 `static`、`field`，以及 subroutine 層級的 `argument`、`var`，提供 `define()`、`varCount()`、`kindOf()`、`typeOf()`、`indexOf()`。
- `VMWriter`：封裝 `push`、`pop`、`arithmetic`、`label`、`goto`、`if-goto`、`call`、`function`、`return` 等 VM 指令。

程式碼生成的重點如下：

| 語法 | 生成方式 |
|---|---|
| 變數 | 依 symbol kind 對應 `local`、`argument`、`static`、`this` |
| 欄位與 `this` | constructor 先用 `Memory.alloc` 設定 `pointer 0`；method 用 `argument 0` 設定 `pointer 0` |
| 整數與字串 | 整數用 `push constant`；字串用 `String.new` 與 `String.appendChar` |
| `true` / `false` / `null` | `true` 用 `push constant 0` 接 `not`；其餘用 `push constant 0` |
| 陣列讀取 | 先推入索引與基底，相加後寫入 `pointer 1`，再讀取 `that 0` |
| 陣列指派 | 先算位址，將右側值暫存 `temp 0`，再設定 `pointer 1` 並寫回 `that 0` |
| `if` / `while` | 使用 `IF_TRUE`、`IF_FALSE`、`IF_END`、`WHILE_EXP`、`WHILE_END` 標籤 |
| 乘法與除法 | 呼叫 `Math.multiply`、`Math.divide` |
| `do` | 呼叫副程式後用 `pop temp 0` 捨棄回傳值 |
| `void return` | 仍push `constant 0` 後執行 `return` |

方法呼叫的處理分成三種情況：

1. `foo(args)`：若目前副程式不是 `function`，先推入 `pointer 0` 當作隱含的 `this`，再呼叫 `ClassName.foo`。
2. `obj.method(args)`：若 `obj` 存在於 symbol table，推入物件參考並以它的型別呼叫 `Type.method`。
3. `Class.method(args)`：若前綴不是變數，視為類別或 OS 呼叫，不推入隱含參數。

另外，`if` 與 `while` 使用各自獨立的標籤計數器，且計數器在每個 subroutine 開始時重置，如此才能與官方編譯器輸出的標籤編號一致。

## 三、執行方式

在 Windows 命令提示字元中執行：

```bat
cd C:\yan\115a\_co\09
run.bat .\Average
```

```bat
cd C:\yan\115a\_co\10
run.bat .\Square
```

```bat
cd C:\yan\115a\_co\11
run.bat .\Square
```

也可以直接指定單一檔案，例如 `run.bat .\Square\Main.jack`。`run.bat` 會先用 `javac -encoding UTF-8` 編譯 Java 原始碼，再執行對應的 driver。

產生的 `.vm` 可以再用第七週的 VMTranslator 轉成 `.asm`，再經組譯器轉成 `.hack`，或直接載入 VMEmulator 測試動畫與記憶體變化。

## 四、遇到的問題與解決

1. **Token 前後關係判斷錯誤**：一開始用 peek 判斷下一個 token，导致解析過早結束。改成「目前 token 尚未消耗」的模型後，所有分析規則都能正確推進。
2. **註解與字串混淆**：字串中可能出現 `//`，因此註解移除必須逐字元掃描，並記錄是否處於字串狀態。
3. **陣列指派堆疊順序**：`let a[i] = expr` 不能先設定 `pointer 1`，否則回傳值會被當成位址彈出。解決方式是先算出位址、將 expr 存入 `temp 0`、再設定 `pointer 1` 並寫回。
4. **方法的隱含參數**：方法呼叫需要把 `this` 放在 `argument 0`，因此 parameter list 的索引要從 1 開始。
5. **布林常數表示**：官方輸出把 `true` 轉成 `push constant 0` 加 `not`，而不是 `push constant 1` 加 `neg`，已調整成一致寫法。
6. **標籤編號**：`if` 與 `while` 若共用計數器，標籤會與官方輸出不同，改為兩個獨立計數器後完全吻合。

## 五、驗證結果

- `09/`：使用 `10/ArrayTest/Main.jack` 及其他測試檔產生 `T.xml`，與官方 `MainT.xml` 等檔案逐行比對一致；額外產生的 `.vm` 也與官方 `JackCompiler` 一致。
- `10/`：對 `ArrayTest`、`ExpressionLessSquare`、`Square` 三個資料夾的所有 `.jack` 產生 XML，與官方 `.xml` 逐行比對一致；`ArrayTest` 與 `Square` 的 `.vm` 與官方輸出一致。
- `11/`：對 `Average`、`ComplexArrays`、`ConvertToBin`、`Pong`、`Seven`、`Square` 所有檔案產生 VM，與 Nand2Tetris 官方 `JackCompiler` 的輸出逐行比對一致。

`10/ExpressionLessSquare` 是專門給語法分析器使用的測試檔，刻意缺少完整運算式，官方 `JackCompiler` 本身也會拒絕它，所以該資料夾的 `.vm` 僅供參考，不納入官方輸出比對。

## 六、結語

這次實作把前三週的 tokenizer、parser、code generator 串成一條完整編譯器管線，也實際練習了符號表、堆疊式 VM、方法呼叫慣例與官方測試比對。相較於只讓程式「可以動」，这次更要求輸出與官方編譯器一致，因此能發現標籤編號、常數生成方式與陣列指派順序等細節差異。

---

本 Jack 語言編譯器的程式撰寫、測試與本 README 報告，皆使用 [opencode](https://opencode.ai) 完成。
