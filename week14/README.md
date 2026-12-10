# 課程：計算機結構 -- 學生作業與專案

欄位 | 內容
-----|--------
學期 | 115 學年上學期
教師 | [陳鍾誠](https://www.nqu.edu.tw/educsie/index.php?act=blog&code=list&ids=4)
學校 | [金門大學資訊工程系](https://www.nqu.edu.tw/educsie/index.php)
學生 | 陳秉硯
學號 | 25

---

## 一、這份文件是什麼

本文件統整 `115a/_co` 資料夾中的所有作業與專案，並記錄我修習「計算機結構」這門課的學習心得。整門課以 **Nand2Tetris（*The Elements of Computing Systems*）** 為主軸，從最底層的 NAND 閘一路往上建到作業系統，完整走過「邏輯閘 → ALU → 記憶體 → CPU → 組譯器 → VM → 編譯器 → 作業系統」這條電腦的建構之路；另外還包含 EDA 工具實作報告與期中作業紀錄。

---

## 二、專案總覽

| 資料夾 | 對應主題 | 主要產出 |
|--------|----------|----------|
| `01/` | 專案 1：布林邏輯閘 | 15 個 `.hdl`（And、Or、Not、Xor、Mux、DMux 及其多 bit / 多通道版本） |
| `02/` | 專案 2：算術邏輯單元 | HalfAdder、FullAdder、Add16、Inc16、ALU |
| `03/` | 專案 3：循序邏輯 | `a/`：Bit、Register、RAM8、RAM64、PC；`b/`：RAM512、RAM4K、RAM16K |
| `04/` | 專案 4：機器語言 | `fill/Fill.asm`、`mult/mult.asm` |
| `05/` | 專案 5：電腦架構 | `CPU.hdl`、`Memory.hdl`、`Computer.hdl` |
| `06/` | 專案 6：組譯器輸入 | Add、Max、Rect、Pong 的 `.asm`（含 `L` 版） |
| `07/` | 專案 7：VM 轉譯器 Part I | `VMTranslator/`（Java）＋ StackArithmetic、MemoryAccess 測試 |
| `08/` | 專案 8：VM 轉譯器 Part II | ProgramFlow、FunctionCalls 測試與轉譯結果 |
| `09/` | 專案 9：Jack Tokenizer | `JackTokenizer.java`、`TokenizerMain.java` |
| `10/` | 專案 10：語法分析器 | 產生 `<Name>.xml`、`<Name>T.xml` 的 `CompilationEngine` |
| `11/` | 專案 11：Jack 編譯器 | `SymbolTable`、`VMWriter`、`CompilationEngine`，輸出 `.vm` |
| `12/` | 專案 12：作業系統 | 8 個 OS 類別（Array、Math、Memory、Screen、Output、Keyboard、String、Sys） |
| `13/` | 專案 13：自由發揮 | 課程完成通知（`more fun to go.txt`） |
| `week8/` | EDA 軟體報告 | veryl2chip 虛擬 FPGA 實作與遊玩報告 |
| `week10/` | Hack 組譯器實作 | `Assembler.java` 與完整實作筆記 |
| `week13/` | OS 導讀 | Jack OS 原始碼導讀 |
| `Midtrem/` | 期中作業紀錄 | 各週作業繳交與連結總表 |
| `20261015_110402 (1).JPG` | HW6 | Hack CPU 電路圖 |

> 說明：`week10` 是專案 6 組譯器的實際程式碼，`week13`／`week8` 則是對應章節的延伸報告；編號資料夾與週次資料夾內容彼此互補。

---

## 三、各階段內容摘要

### 第 1～3 章：從邏輯閘到記憶體（`01`～`03`）

- **`01` 布林邏輯**：只用 Nand 就組合出 And、Or、Not、Xor、Mux、DMux，以及 16-bit、4-way、8-way 等擴充版本。這一步讓我體會到「所有數位電路都可以化約成 NAND」。
- **`02` 算術電路**：由 HalfAdder、FullAdder 疊出 16-bit 加法器，再用 Inc16 與控制邏輯做出 Hack 的 ALU，能依 6 個控制位執行加、減、位元運算與比較。
- **`03` 循序邏輯**：用 D 正反器（DFF）建出 Bit、Register，再往上堆出 RAM8 → RAM64 → RAM512 → RAM4K → RAM16K，最後完成內含計數與跳躍邏輯的 PC。`a/` 與 `b/` 分開放基礎與大型記憶體。

### 第 4～5 章：機器語言與電腦（`04`～`05`）

- **`04` 機器語言**：以組合語言撰寫 `mult.asm`（乘法）與 `fill.asm`（依鍵盤輸入塗滿螢幕），練習 A/D 暫存器、跳躍與記憶體對映 I/O。
- **`05` 電腦架構**：完成 `CPU.hdl`（指令解碼、ALU、A/D 暫存器、PC 跳躍判斷）、`Memory.hdl` 與 `Computer.hdl`，把 CPU、ROM、RAM 整合成一台可執行的 Hack 電腦。`CPU.hdl` 中的中文註解記錄了每個控制位的作用。

### 第 6～8 章：組譯器與 VM（`06`～`08`、`week10`）

- **組譯器（`week10/Assembler.java`）**：以 Java 實作 **兩遍掃描（Two-Pass）** 組譯器，把 `.asm` 翻成 16-bit `.hack`。第一遍建立標籤符號表，第二遍翻譯 A/C 指令並從 RAM[16] 起配置變數位址。已用 `Add`、`Max`、`Rect` 及大型程式 `Pong` 與官方組譯器逐行比對，結果一致。
- **VM 轉譯器（`07`～`08`）**：把 `.vm` 轉成 Hack 組合語言，分兩部分完成：
  - Part I（`07`）：算術指令（add/sub/eq/gt/lt…）與記憶體區段（local、argument、this、that、constant、temp、pointer、static）。
  - Part II（`08`）：程式流程（label／goto／if-goto）與函式呼叫（function／call／return／bootstrap），實作呼叫堆疊、`ARG`/`LCL` 還原與 `Sys.init` 啟動碼。
  - 所有測試（BasicLoop、FibonacciSeries、SimpleFunction、NestedCall、FibonacciElement、StaticsTest）輸出皆與 `.cmp` 相符。

### 第 9～11 章：Jack 編譯器（`09`～`11`）

三週逐步把高階語言編譯成 VM 碼，串成一條完整編譯器管線：

| 階段 | 重點 | 驗證 |
|------|------|------|
| `09` Tokenizer | 逐字元掃描，正確處理 `//`、`/* */` 與字串中的符號 | `T.xml` 與官方一致 |
| `10` Syntax Analyzer | 遞迴下降分析，輸出巢狀 XML 語法樹 | `xml` 與官方一致 |
| `11` Jack Compiler | `SymbolTable` + `VMWriter` 產生 `.vm`，處理方法隱含 `this`、陣列存取、if/while 標籤 | `.vm` 與官方 `JackCompiler` 逐行一致 |

實作中特別花時間修正：token 消耗順序、註解與字串混淆、陣列指派的堆疊順序、方法呼叫的隱含參數，以及 if/while 標籤編號要與官方輸出吻合。

### 第 12 章：作業系統（`12`、`week13`）

以 Jack 實作 8 個 OS 類別，並在 `week13` 寫了完整的原始碼導讀：

- **`Memory` / `Array`**：first-fit 堆積配置器，含區塊分割與釋放合併。
- **`Math`**：CPU 沒有乘除法指令，因此用移位相加實作乘法、還原除法實作除法、逐位逼近實作開根號。
- **`Screen` / `Output`**：以字組為單位繪圖（Bresenham 直線、中點圓），文字用 8×11 字型與移位表處理奇偶欄。
- **`Keyboard` / `String` / `Sys`**：記憶體對映鍵盤輸入、字串物件，以及 `Sys.init` 的初始化順序與 halt/error 機制。

### 課外延伸（`week8` EDA 報告）

`week8` 以開源 EDA 工具 **veryl2chip** 走過一次「RTL → 模擬 → 合成 → 佈局繞線 → 時序分析 → 燒進虛擬 FPGA」的完整流程，並在虛擬 iCEBreaker 上玩「猜數字」遊戲。這份報告把 Nand2Tetris「由下而上」的觀點，補上「由上而下」的真實晶片設計視角。

### 期中紀錄（`Midtrem`）

`Midtrem/README.md` 是一張作業追蹤表，記錄第 3～8 週的習題內容、繳交狀況與各資料夾連結，包含第 6 週的 HackCPU 電路圖作業。

---

## 四、學習心得

### 1. 抽象層是這門課最重要的一課

這門課最震撼的地方，是每個階段都「只用前一階段做好的東西」。第 1 章只給你一顆 NAND，最後卻能跑起 Jack 程式。每往上爬一層，我就更理解所謂「抽象」不是逃避細節，而是把細節封裝好、讓上層能安心使用。等到回頭看 `CPU.hdl`，才發現一整台電腦其實就是幾個暫存器、一個 ALU 和一堆多工器的組合。

### 2. 測試與比對，比「能動」更重要

寫 VM 轉譯器和 Jack 編譯器時，程式「跑得動」和「與官方輸出一致」是兩件事。我花最多時間的不是寫功能，而是逐行比對 `.cmp`、`.xml`、`.vm`，找出標籤編號、常數生成方式、陣列指派順序等細微差異。這讓我第一次真切體會到業界為什麼說「驗證占設計週期的一大半」。

### 3. 從「寫程式」到「理解電腦怎麼跑程式」

以前寫高階語言時，`a = b + c` 對我來說只是一個敘述。走完這門課後，我知道它會變成：載入位址、透過 ALU 相加、寫回記憶體，再往上被編譯器翻成 VM 指令、被轉譯器翻成組合語言、被組譯器翻成 16 位元機器碼。這種「看穿每一層」的感覺，是這門課給我最大的收穫。

### 4. 軟硬體其實是同一條連續光譜

`week8` 的 EDA 報告讓我看到另一條路：同一段 RTL 可以合成、佈局、繞線，最後變成 FPGA 位元流或 ASIC。它和 Nand2Tetris 的差別只是「起點與終點不同」，中間的抽象概念其實相通。這讓我理解計算機結構不是純理論，而是真的能落地成晶片。

### 5. 工具是助力，理解才是目的

這門課大量使用 AI 工具（opencode）協助整理文件、除錯與比對輸出。工具確實大幅加速了流程，但也讓我更警惕：如果只是貼上程式碼而不懂背後的兩遍掃描、呼叫堆疊或符號表，遇到問題就會卡死。真正的收穫來自「親手把每一層接起來」的過程。

### 6. 對「限制」的理解也是成長

實作 OS 時才發現，Hack 沒有乘除法、沒有中斷、沒有垃圾回收，`Sys.wait` 只是忙碌等待。這些限制逼我用最基本的加減與位元運算去實作乘法、除法、開根號與繪圖。理解一個系統「不能做什麼」，往往和知道它「能做什麼」一樣重要。

---

## 五、總結

從 `01` 的 NAND 閘到 `12` 的作業系統，這個資料夾記錄了一台電腦從無到有的完整過程：**邏輯閘 → ALU → 記憶體 → CPU → 機器碼 → 組譯器 → VM → 編譯器 → 作業系統**。這門課讓我不再只是「使用電腦」，而是真正理解電腦是怎麼被一層一層建構出來的。搭配 `week8` 的 EDA 實作，我也把視野從課本延伸到真實的晶片設計流程。

如果說這門課只留給我一句話，那會是：**複雜的系統不是一次寫成的，而是靠一層層可靠的抽象堆疊起來的。** 而每一層能不能站得住，靠的就是測試、驗證與對細節的堅持。

---

## 六、使用工具與資料來源

- 主要教材：[Nand2Tetris 官方網站](https://www.nand2tetris.org/)、*The Elements of Computing Systems*（Noam Nisan & Shimon Schocken）
- 課程工具：Nand2Tetris HDL / CPU / VM / JackCompiler 模擬器
- EDA 延伸：[veryl2chip IDE](https://ccc-eda.github.io/veryl2chip/web/dist/index.html)、[veryl2chip GitHub](https://github.com/ccc-eda/veryl2chip/)、[hack-computer GitHub](https://github.com/ccc-js/hack-computer)、Cornell ECE 5745
- 文件整理與除錯輔助：[opencode](https://opencode.ai)（AI coding agent）
