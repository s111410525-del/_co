# nand2tetris 作業系統（Jack OS）導讀

本文件整理 `C:\yan\nand2tetris` 中「作業系統」相關原始碼的內容，說明它的定位、啟動流程、記憶體配置，以及 8 個 OS 類別（Array、Math、Memory、Screen、Output、Keyboard、String、Sys）的 API 與實作原理。

> 對應課程：nand2tetris / The Elements of Computing Systems，專案 12（Operating System）。

---

## 1. 這個「作業系統」是什麼？

nand2tetris 的 OS 並不是 Linux / Windows 那種含程序管理、檔案系統的作業系統，而是一個**用 Jack 語言寫成的執行期函式庫（runtime library）**，提供 Jack 程式所需的基礎服務：

- 記憶體配置與釋放（`Memory.alloc` / `deAlloc`）
- 陣列與字串物件（`Array`、`String`）
- 數學運算（乘法、除法、開根號，因為 Hack CPU 沒有乘除法指令）
- 螢幕繪圖（`Screen`）與文字輸出（`Output`）
- 鍵盤輸入（`Keyboard`）
- 程式啟動、停止、等待與錯誤處理（`Sys`）

它和一般程式一樣被編譯成 VM 碼，在 Hack 平台上執行；**不是**特權模式的核心程式，也沒有中斷、排程等機制。

---

## 2. 檔案在哪裡？三種形態

這份 nand2tetris 目錄中，OS 以三種形式存在，閱讀時要分清楚：

| 位置 | 內容 | 用途 |
|------|------|------|
| `projects/12/*.jack` | 8 個 OS 類別的**作業骨架** | 只有 API 註解與少數資料（例如 `Output` 的字型表），大部分方法內容是空的，要學生自己實作 |
| `tools/OS/*.vm` | 已完成的 OS 參考實作（編譯後的 VM 碼） | 想了解「實際怎麼做」時看這裡 |
| `tools/builtInVMCode/*.class` | 以 Java 實作、內建在 VM 模擬器中的 OS | VM 模擬器在沒有載入 OS `.vm` 時，直接以這些 Java 類別提供系統呼叫 |

因此：

- 若目的是**看懂 OS 的實作**：主要閱讀 `tools/OS/*.vm`。
- 若目的是**寫作業**：編輯 `projects/12/*.jack`，再編譯成 `.vm` 測試。
- `projects/12` 的 `.jack` 檔不是完整解答；例如 `Output.jack` 的字型表把字母 `A` 留成空白（`projects/12/Output.jack:73`），而參考實作 `tools/OS/Output.vm:500` 已經填好。

各檔案行數概況：

| 類別 | Jack 骨架行數 | 參考 VM 實作行數 |
|------|--------------|------------------|
| Array | 22 | 23 |
| Keyboard | 55 | 102 |
| Math | 49 | 408 |
| Memory | 33 | 376 |
| Output | 202 | 1852 |
| Screen | 42 | 806 |
| String | 63 | 393 |
| Sys | 27 | 83 |

---

## 3. OS 在整個系統中的位置

Jack 程式的執行鏈：

```text
Jack 原始碼 (*.jack)
   │  JackCompiler
   ▼
VM 碼 (*.vm)
   │  VM Translator（專案 7-8 的成果）
   ▼
組合語言 (*.asm)
   │  Assembler（專案 6 的成果）
   ▼
Hack 機器碼 (*.hack)
   │  載入 Hack CPU 執行
   ▼
```

OS 本身也只是「一堆 Jack 類別」，和一般程式一起被編譯、連結。當 VM 碼呼叫 `Math.multiply`、`Output.printString` 等系統函式時，會跳到對應的 OS 函式實作。

在 VM 模擬器中，若沒有提供 OS 的 `.vm` 檔，模擬器會使用 `tools/builtInVMCode` 的 Java 版 OS，讓程式可以直接執行。

---

## 4. 啟動流程：`Sys.init`

VM 規定的進入點是 `Sys.init`。參考實作在 `tools/OS/Sys.vm:1`，等價的 Jack 邏輯如下：

```jack
function void Sys.init() {
    do Memory.init();
    do Math.init();
    do Screen.init();
    do Output.init();
    do Keyboard.init();
    do Main.main();
    do Sys.halt();
}
```

重點：

1. **初始化順序有依賴關係**：`Screen`、`Output` 會用到 `Math`（乘法、除法）與 `Memory`（`Array.new`），所以 `Memory.init`、`Math.init` 必須先執行。
2. 初始化完成後呼叫使用者的 `Main.main`。
3. `Main.main` 返回後呼叫 `Sys.halt()`，讓程式停止（進入無窮迴圈）。
4. `Sys.init` 最後回傳 0。

`Sys.halt` 的實作就是一個永遠跳回自己的無窮迴圈（`tools/OS/Sys.vm:18`）。

---

## 5. Hack 記憶體地圖

OS 直接操作記憶體，因此需要知道 Hack 平台的記憶體配置：

| 位址範圍 | 用途 |
|----------|------|
| `0` | SP（堆疊指標） |
| `1` | LCL（區域變數基底） |
| `2` | ARG（參數基底） |
| `3` | THIS（物件基底） |
| `4` | THAT（陣列基底） |
| `5`–`12` | temp（暫存器 R5–R12） |
| `13`–`15` | R13–R15 |
| `16`–`255` | static（靜態變數） |
| `256`–`2047` | stack（呼叫堆疊） |
| `2048`–`16383` | heap（`Memory.alloc` 配置的物件） |
| `16384`–`24575` | screen（8192 個 16-bit 字組，共 131072 像素） |
| `24576` | keyboard（記憶體對應輸入） |
| `24577`–`32767` | 未使用 |

- **螢幕**：寬 512、高 256；每個記憶體字組存 16 個水平像素，共 `512 × 256 / 16 = 8192` 字組。
- **鍵盤**：讀取位址 `24576` 即可取得目前按下的鍵碼。

> 小提醒：`projects/12/Screen.jack:7` 的註解寫成「512 rows of 256 pixels」，把寬高寫反了；實際程式驗證 `x` 介於 `0..511`、`y` 介於 `0..255`（`tools/OS/Screen.vm:121`），也就是寬 512、高 256。以程式為準。

---

## 6. 類別總覽

| 類別 | 責任 | 主要 API |
|------|------|----------|
| `Sys` | 啟動、停止、等待、錯誤 | `init`、`halt`、`wait`、`error` |
| `Memory` | RAM 讀寫、heap 配置 | `init`、`peek`、`poke`、`alloc`、`deAlloc` |
| `Array` | 陣列物件 | `new`、`dispose` |
| `Math` | 整數數學函式 | `init`、`multiply`、`divide`、`sqrt`、`max`、`min`、`abs` |
| `Screen` | 像素繪圖 | `init`、`clearScreen`、`setColor`、`drawPixel`、`drawLine`、`drawRectangle`、`drawCircle` |
| `Output` | 文字輸出與游標 | `init`、`moveCursor`、`printChar`、`printString`、`printInt`、`println`、`backSpace` |
| `Keyboard` | 鍵盤輸入 | `init`、`keyPressed`、`readChar`、`readLine`、`readInt` |
| `String` | 字串物件 | `new`、`dispose`、`length`、`charAt`、`setCharAt`、`appendChar`、`eraseLastChar`、`intValue`、`setInt`、`newLine`、`backSpace`、`doubleQuote` |

---

## 7. 各類別詳解

### 7.1 `Sys`

檔案：`projects/12/Sys.jack`、`tools/OS/Sys.vm`

| 函式 | 行為 |
|------|------|
| `function void init()` | 依序初始化 Memory、Math、Screen、Output、Keyboard，呼叫 `Main.main`，最後 `Sys.halt` |
| `function void halt()` | 無窮迴圈，停止程式 |
| `function void wait(int duration)` | 忙碌等待約 `duration` 毫秒 |
| `function void error(int errorCode)` | 在螢幕印出 `ERR<errorCode>`，然後停止 |

`Sys.wait` 用兩層迴圈做粗略延遲：外層跑 `duration` 次，內層固定跑 50 次（`tools/OS/Sys.vm:28`）。這不是精確計時，只是「大約」等待。`duration < 0` 會觸發 `Sys.error(1)`。

`Sys.error` 會依序印出字元 `E`、`R`、`R`，再印出錯誤碼，最後 halt（`tools/OS/Sys.vm:67`）。

---

### 7.2 `Memory`

檔案：`projects/12/Memory.jack`、`tools/OS/Memory.vm`

| 函式 | 行為 |
|------|------|
| `function void init()` | 初始化 heap，建立第一個大型空閒區塊 |
| `function int peek(int address)` | 讀取 `RAM[address]` |
| `function void poke(int address, int value)` | 寫入 `RAM[address] = value` |
| `function int alloc(int size)` | 從 heap 配置 `size` 個字組，回傳可用區塊的起始位址 |
| `function void deAlloc(Array o)` | 釋放先前配置的物件 |

實作要點：

- `peek` / `poke` 會加上一個靜態的基準位移 `base`（參考實作中 `base = 0`），方便調整 RAM 的存取起點。
- **heap 從位址 2048 開始**，到 16383 為止。
- 每個配置區塊有 **2 個字組的標頭**：
  - `mem[block]`：區塊大小（參考實作中以 `0` 表示「已配置」）
  - `mem[block + 1]`：下一個區塊的位址（空閒串列）
- `alloc`：
  1. 從 2048 開始掃描空閒區塊。
  2. 遇到相鄰的空閒區塊會嘗試合併，降低碎裂。
  3. 找到足夠大的區塊後，若剩餘空間夠大就分割成兩塊。
  4. 將區塊標記為已配置，回傳 `block + 2`（跳過標頭）。
- `deAlloc`：
  1. 由物件位址反推標頭（`o - 2`）。
  2. 把區塊標回空閒，並與下一個空閒區塊合併。
- `alloc` 配置 0 個字組時，會自動當成 1 個字組處理（避免配置出無法使用的區塊）。

`Array` 與 `String` 都建立在 `Memory.alloc` 之上，所以 `Memory` 是整個 OS 的地基。

---

### 7.3 `Array`

檔案：`projects/12/Array.jack`、`tools/OS/Array.vm`

```jack
function Array new(int size);
method void dispose();
```

- `Array.new(size)`：檢查 `size > 0`，然後呼叫 `Memory.alloc(size)`。
- `Array.dispose()`：呼叫 `Memory.deAlloc(this)` 釋放自己。
- 在 Jack 中，`arr[i]` 的底層就是「基底位址 + i」的記憶體存取，因此陣列元素可以是整數、字元，也可以是物件參考。

錯誤：`size <= 0` 會觸發 `Sys.error(2)`（`Array.new(0)` 也不合法）。

---

### 7.4 `Math`

檔案：`projects/12/Math.jack`、`tools/OS/Math.vm`

Jack 編譯器會把 `*` 編譯成 `Math.multiply`、把 `/` 編譯成 `Math.divide`，所以這兩個函式等於 CPU 的乘除法指令。

| 函式 | 演算法 | 複雜度 |
|------|--------|--------|
| `init()` | 建立 `powersOfTwo[0..15] = 1, 2, 4, ..., 32768`（最後一個在 16 位元中為 `-32768`） | O(n) |
| `multiply(x, y)` | 移位相加（shift-and-add） | O(n) |
| `divide(x, y)` | 長除法／還原除法（restoring division） | O(n) |
| `sqrt(x)` | 由高位往低位逐位嘗試（bitwise） | O(n²)（每次嘗試呼叫 O(n) 的乘法） |
| `max(a, b)` | 比較 | O(1) |
| `min(a, b)` | 比較 | O(1) |
| `abs(x)` | 若為負則取負號 | O(1) |

其中 `n = 16`（Hack 整數為 16 位元二補數）。原始 Jack 註解說「所有函式皆為 O(n)」，但 `sqrt` 內部會呼叫 `multiply`，嚴格來說是 O(n²)。

**乘法**（`tools/OS/Math.vm:65`）：
- 先處理正負號，最後再補上負號。
- 逐一檢查 `y` 的每個位元，若為 1 就把目前的 `x` 加到結果。
- 每輪 `x` 加倍（左移），`y` 的位元索引加一。
- 為了效率，會把較小的數當作乘數（只掃描它的位元），較大的數當作被乘數（累加它的倍數）。

**除法**（`tools/OS/Math.vm:157`）：
- 除數為 0 時觸發 `Sys.error(3)`。
- 先取絕對值並記錄結果正負號。
- 建立「除數的倍數表」：`d, 2d, 4d, ...`（用相加產生）。
- 由最大的倍數往下扣，能扣就設商對應的位元，最後依正負號調整。
- 回傳整數除法（捨去小數）。

**開根號**（`tools/OS/Math.vm:330`）：
- 從位元 7 開始（因為 `sqrt(32767) = 181 < 256`）。
- 每次把候選位元加進答案，計算 `candidate²`。
- 若平方不超過 `x`（且沒有溢位成負數），就保留該位元。
- 最後得到 `floor(sqrt(x))`。

> 注意：`Math.init` 必須在使用乘法、除法、開根號前呼叫；`Sys.init` 已負責這件事。

---

### 7.5 `Screen`

檔案：`projects/12/Screen.jack`、`tools/OS/Screen.vm`

Hack 螢幕：寬 512、高 256。記憶體中每個字組（16 bits）代表 16 個水平像素，**bit 0 是最左邊的像素**（LSB 在左）。

| 函式 | 行為 |
|------|------|
| `init()` | 準備螢幕基底位址與 16 個位元遮罩 |
| `clearScreen()` | 把 8192 個螢幕字組歸零（全白） |
| `setColor(boolean b)` | 設定之後繪圖的顏色：`true` = 黑、`false` = 白 |
| `drawPixel(x, y)` | 畫一個像素 |
| `drawLine(x1, y1, x2, y2)` | 畫線 |
| `drawRectangle(x1, y1, x2, y2)` | 畫實心矩形 |
| `drawCircle(x, y, r)` | 畫實心圓（圓必須完全落在螢幕內） |

實作要點：

- 顏色以靜態變數保存；`updateLocation(word, mask)` 會依顏色決定：
  - 黑色：`word | mask`（把位元設為 1）
  - 白色：`word & ~mask`（把位元設為 0）
- **drawPixel**：先檢查座標範圍，計算 `word = y * 32 + x / 16`、`bit = x % 16`，再用遮罩更新。
- **drawLine**：使用 Bresenham 直線演算法；會依斜率交換 x/y 角色，確保沿著主要軸逐點前進，並用誤差項決定另一軸是否加一。也會處理端點順序。
- **drawRectangle**：以「字組」為單位批次處理：
  - 每一列的第一個與最後一個字組用遮罩處理不滿 16 像素的邊界。
  - 中間完整字組直接設為全黑（`-1`）或全白（`0`），比逐像素快很多。
- **drawCircle**：使用中點圓演算法（midpoint circle algorithm），每一輪透過 `drawSymetric` 畫出對稱的 8 個位置；`drawSymetric` 內部用 `drawHorizontal` 畫水平線，所以參考實作畫出的是**實心圓**。
- 座標超出範圍時會觸發 `Sys.error`（見第 9 節）。

---

### 7.6 `Output`

檔案：`projects/12/Output.jack`、`tools/OS/Output.vm`

文字模式：

- 每個字元為 **8 像素寬 × 11 像素高**（含字元間距與行距）。
- 螢幕可容納 **64 欄 × 23 列**：`64 × 8 = 512` 寬、`23 × 11 = 253` 高。
- 游標預設在左上角，位置以「第幾列、第幾欄」表示。
- `Output` 內部用一個 `Array` 儲存 127 個字元的點陣圖（`charMaps`）；索引 0 是黑方塊，用於無法顯示的字元。

| 函式 | 行為 |
|------|------|
| `init()` | 初始化螢幕、字型表、游標 |
| `initMap()` | 建立 127 個字元的 11 列點陣圖 |
| `create(...)` | 建立單一字元的點陣圖 |
| `getMap(char c)` | 取得字元點陣圖；超出 `32..126` 時傳回黑方塊 |
| `moveCursor(i, j)` | 把游標移到第 `i` 列、第 `j` 欄，並清除該格 |
| `printChar(c)` | 在游標處印出字元並前進 |
| `printString(s)` | 印出整個字串 |
| `printInt(i)` | 把整數轉成字串後印出 |
| `println()` | 換行 |
| `backSpace()` | 游標退回一格並清除 |

**字型與移位表**：

- 螢幕每個字組有 16 像素，但一個字元只有 8 像素寬。
- 因此字元會落在字組的低 8 位（偶數欄）或高 8 位（奇數欄）。
- `createShiftedMap`（`tools/OS/Output.vm:1472`）會為索引 `0` 與可顯示字元 `32..126` 建立移位表：把每一列 `× 256`，得到「左移 8 位」的版本，供奇數欄使用。
- `drawChar`（`tools/OS/Output.vm:1583`）每次處理 11 列：
  - 偶數欄：清除低 byte，再 OR 上原始點陣圖。
  - 奇數欄：清除高 byte，再 OR 上移位後的點陣圖。
- 游標以「半格」為單位前進：同一字組先畫低 byte，再畫高 byte，然後才移動到下一字組。

**`printChar` 的特殊字元**：

- `String.newLine()`（128）→ `println()`
- `String.backSpace()`（129）→ `backSpace()`
- 其他 → 畫字元並推進游標；若已到第 32 個字組（等於第 64 欄）就自動換行。

`Output.printInt` 使用一個靜態的 6 字元 `String` 暫存轉換結果（`tools/OS/Output.vm:1770`）。

---

### 7.7 `Keyboard`

檔案：`projects/12/Keyboard.jack`、`tools/OS/Keyboard.vm`

鍵盤是記憶體對應 I/O：位址 `24576` 存放目前按下的鍵碼，沒按鍵時為 0。

| 函式 | 行為 |
|------|------|
| `init()` | 目前無需初始化（直接回傳） |
| `keyPressed()` | 回傳目前按下的鍵；沒按鍵回傳 0 |
| `readChar()` | 等待按鍵「按下再放開」，回顯字元並回傳 |
| `readLine(message)` | 顯示提示訊息，讀入一行文字，處理 backspace，回傳 `String` |
| `readInt(message)` | 讀入一行文字後轉成整數 |

`readChar` 的行為（`tools/OS/Keyboard.vm:8`）：

1. 先在目前游標位置印出字元 0（黑色方塊）當作可見游標。
2. 等待 `keyPressed()` 變成非 0（按下）。
3. 記錄按鍵，等待它變成 0（放開）。
4. 印出 backspace 擦掉方塊，再印出按鍵字元（回顯），回傳字元。

特殊鍵碼（定義於 `Keyboard.jack` 註解）：

| 按鍵 | 鍵碼 |
|------|------|
| new line | 128 |
| backspace | 129 |
| 左、上、右、下 | 130、131、132、133 |
| home、end | 134、135 |
| page up、page down | 136、137 |
| insert、delete | 138、139 |
| ESC | 140 |
| F1–F12 | 141–152 |

`readLine` 會建立一個最大長度 80 的字串，逐字元讀入；遇到 newline 結束，遇到 backspace 則刪除最後一個字元。`readInt` 則是 `readLine` + `String.intValue`。

---

### 7.8 `String`

檔案：`projects/12/String.jack`、`tools/OS/String.vm`

`String` 的物件內部有三個欄位：

| 欄位 | 意義 |
|------|------|
| `this 0` | 最大長度 `maxLength` |
| `this 1` | 存放字元的 `Array` |
| `this 2` | 目前長度 `length` |

| 函式 | 行為 |
|------|------|
| `constructor String new(int maxLength)` | 建立空字串；`maxLength > 0` 時配置字元陣列 |
| `dispose()` | 釋放字元陣列與物件本身 |
| `length()` | 回傳目前長度 |
| `charAt(j)` | 回傳第 `j` 個字元（越界會報錯） |
| `setCharAt(j, c)` | 設定第 `j` 個字元（越界會報錯） |
| `appendChar(c)` | 在尾端附加字元並回傳自己（已滿會報錯） |
| `eraseLastChar()` | 刪除最後一個字元（空字串會報錯） |
| `intValue()` | 解析字串開頭的整數（可含負號，遇到非數字停止） |
| `setInt(val)` | 把整數轉成字串存入自己 |
| `newLine()` | 回傳 128 |
| `backSpace()` | 回傳 129 |
| `doubleQuote()` | 回傳 34（`"`） |

實作細節：

- `new` 先配置 3 個字組給物件，再視需要配置 `maxLength` 個字元的陣列。
- `intValue` 會處理開頭的 `-`，然後逐位 `result = result * 10 + digit`，遇到非數字就停止。
- `setInt` 先用重複除法取出每一位數字（存到暫存陣列），再反轉寫入字串；會處理 0 與負數。
- 字串容量不足時會觸發 `Sys.error(19)`。

---

## 8. 關鍵演算法整理

### 8.1 記憶體配置器（heap allocator）

- 位置：`tools/OS/Memory.vm`
- 起點：2048
- 標頭：2 字組（大小 / 下一個區塊）
- 策略：
  - **First fit**：從 2048 開始找第一個足夠大的空閒區塊。
  - **分割（split）**：剩餘空間夠大時切成兩塊。
  - **合併（coalesce）**：釋放時與下一個空閒區塊合併，減少外部碎片。
- 沒有垃圾回收；物件必須明確呼叫 `dispose()` / `deAlloc()` 釋放。

### 8.2 乘法、除法、開根號

因為 Hack CPU 只有加減、位元運算與比較，OS 必須用軟體實作：

- **乘法**：shift-and-add，O(16)。
- **除法**：以倍數表做還原除法，O(16)。
- **開根號**：逐位元逼近，O(16)。
- 全部使用 16 位元二補數；需小心溢位（例如 `32768` 會變成 `-32768`）。

### 8.3 螢幕繪圖

- 像素位元排列：**bit 0 在左**，因此遮罩表為 `1, 2, 4, ..., 32768`。
- 以「字組」為單位更新，減少記憶體存取次數。
- 直線：Bresenham。
- 圓：midpoint circle，透過 8 向對稱與水平線填滿。

### 8.4 文字輸出

- 字型固定 8×11，11 列點陣。
- 偶數欄存低 byte、奇數欄存高 byte（使用移位表）。
- 游標位置同時維護「欄」與「螢幕記憶體位址」；換行時 `static1 = static1 + 352 - static0`（`352 = 32 × 11`，並扣掉目前所在欄位），再把 `static0` 歸零。

---

## 9. 錯誤代碼一覽

`Sys.error(code)` 會顯示 `ERR<code>` 並停止程式。參考實作使用的代碼如下：

| 代碼 | 觸發條件 | 位置 |
|------|----------|------|
| 1 | `Sys.wait` 的 duration 為負 | `tools/OS/Sys.vm:36` |
| 2 | `Array.new` 的 size 小於等於 0 | `tools/OS/Array.vm:9` |
| 3 | `Math.divide` 除以 0 | `tools/OS/Math.vm:165` |
| 4 | `Math.sqrt` 的 x 為負 | `tools/OS/Math.vm:338` |
| 5 | `Memory.alloc` 的 size 為負 | `tools/OS/Memory.vm:48` |
| 6 | `Memory.alloc` 空間不足 | `tools/OS/Memory.vm:177` |
| 7 | `Screen.drawPixel` 座標越界 | `tools/OS/Screen.vm:141` |
| 8 | `Screen.drawLine` 座標越界 | `tools/OS/Screen.vm:208` |
| 9 | `Screen.drawRectangle` 座標非法 | `tools/OS/Screen.vm:386` |
| 12 | `Screen.drawCircle` 圓心越界 | `tools/OS/Screen.vm:711` |
| 13 | `Screen.drawCircle` 圓超出螢幕 | `tools/OS/Screen.vm:741` |
| 14 | `String.new` 的 maxLength 為負 | `tools/OS/String.vm:12` |
| 15 | `String.charAt` 索引越界 | `tools/OS/String.vm:72` |
| 16 | `String.setCharAt` 索引越界 | `tools/OS/String.vm:99` |
| 17 | `String.appendChar` 字串已滿 | `tools/OS/String.vm:122` |
| 18 | `String.eraseLastChar` 空字串 | `tools/OS/String.vm:149` |
| 19 | `String.setInt` 容量不足 | `tools/OS/String.vm:251` |
| 20 | `Output.moveCursor` 列/欄越界 | `tools/OS/Output.vm:1665` |

> 注意：這些是「參考實作」的代碼。你自己寫的版本可以選擇相同代碼，測試程式通常只檢查行為，不一定檢查錯誤碼。

---

## 10. 如何編譯與測試

工具位於 `C:\yan\nand2tetris\tools`：

```bat
:: 編譯整個資料夾的 .jack（會產生同名 .vm）
C:\yan\nand2tetris\tools\JackCompiler.bat C:\yan\nand2tetris\projects\12

:: 只編譯單一檔案
C:\yan\nand2tetris\tools\JackCompiler.bat C:\yan\nand2tetris\projects\12\Math.jack

:: 啟動 VM 模擬器（互動模式）
C:\yan\nand2tetris\tools\VMEmulator.bat

:: 直接跑測試腳本（.tst）
C:\yan\nand2tetris\tools\VMEmulator.bat C:\yan\nand2tetris\projects\12\MathTest\MathTest.tst
```

測試資料夾（`projects/12`）：

| 資料夾 | 測試內容 |
|--------|----------|
| `ArrayTest` | 陣列配置、存取、釋放 |
| `MathTest` | 乘、除、開根號、min/max/abs |
| `MemoryTest` | 配置器正確性（含 `MemoryDiag` 進階診斷） |
| `OutputTest` | 文字輸出與字型 |
| `ScreenTest` | 像素、線、矩形、圓 |
| `StringTest` | 字串操作與整數轉換 |
| `KeyboardTest` | 鍵盤輸入（人工操作） |
| `SysTest` | `Sys.wait` 計時（人工操作） |

`MemoryTest/README.txt` 提供了診斷提示：若配置器回傳重複的指標，`RAM[8003]`、`RAM[8004]`、`RAM[8005]` 會出現特定錯誤值，可用來判斷 `alloc` 是否正確。

執行測試後，把模擬器輸出與同資料夾的 `.cmp` 檔比較（可用 `tools/TextComparer.bat`）。

---

## 11. 閱讀與實作建議

1. **先看 API**：`projects/12/*.jack` 的註解說明了每個函式的契約（輸入、輸出、錯誤條件）。
2. **再看參考實作**：`tools/OS/*.vm` 是 VM 指令，可搭配 `projects/12` 的註解對照。
3. **建議實作順序**：
   - `Sys`、`Memory`、`Array`（地基）
   - `Math`（其他類別會用到乘除法）
   - `String`
   - `Screen`
   - `Output`
   - `Keyboard`
4. **先編譯再測試**：每完成一個類別，就用對應的 `*Test` 資料夾驗證。
5. **注意 16 位元溢位**：`32767 + 1 = -32768`，乘法與開根號要避免中間結果溢位。

---

## 12. 限制與注意事項

- 這是**簡化的執行期函式庫**，不是完整的作業系統：沒有檔案系統、程序、執行緒、記憶體保護。
- 記憶體管理是 **first-fit + 合併**，沒有 compaction、沒有 GC；長期配置/釋放可能造成碎片。
- `Sys.wait` 是忙碌等待，計時不精確，且會占用 CPU。
- 螢幕與鍵盤是記憶體對應 I/O，直接讀寫固定位址。
- `projects/12/*.jack` 是**作業骨架**，不是解答；真正的參考實作在 `tools/OS/*.vm`。
- VM 模擬器內建 Java 版 OS（`tools/builtInVMCode`），所以即使沒有載入 OS `.vm` 也能執行系統呼叫；若載入了自己的 `.vm`，則會使用你的實作。

---

## 13. 參考

- 官方網站：<https://www.nand2tetris.org>
- 書籍：Noam Nisan & Shimon Schocken, *The Elements of Computing Systems: Building a Modern Computer from First Principles*
- 原始碼：
  - `projects/12/*.jack`：OS 作業骨架
  - `tools/OS/*.vm`：OS 參考實作（VM 碼）
  - `tools/builtInVMCode/*.class`：VM 模擬器內建 Java 版 OS

---

> 本 README 由 opencode 協助閱讀原始碼後整理完成。
```
