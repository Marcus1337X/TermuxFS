# 字形对照

常规 Aa 字形　**加粗 Aa 字形**

*斜体 Aa 字形*　***粗斜体 Aa 字形***

## 公式与图表

等式右侧应为 55。

$$
\sum_{k=1}^{10} k = \frac{10(10+1)}{2} = 55
$$

$$x = \frac{-b \pm \sqrt{b^2 - 4ac}}{2a}$$

```latex
\begin{pmatrix}1 & 2 \\ 3 & 4\end{pmatrix}
```

流程图应包含两个分支和一个共同终点。

```mermaid
flowchart TD
    A[打开文件] --> B{文件类型}
    B -->|文本| C[编辑]
    B -->|图片| D[查看]
    C --> E[返回列表]
    D --> E
```

```mermaid
sequenceDiagram
    participant U as 用户
    participant E as 编辑器
    U->>E: 打开文档
    E-->>U: 显示正文
    U->>E: 开启预览
    E-->>U: 显示预览
```

预览结束
