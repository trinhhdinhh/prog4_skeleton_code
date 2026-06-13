# Geaux Compiler — Code Generation Backend

A Java implementation of the code generation phase for **Geaux**, a statically-typed language that compiles to C. This is the final stage of a multi-phase compiler pipeline built from scratch.

## What It Does

The compiler takes a parsed Abstract Syntax Tree (AST) and lowers it to a flat, GOTO-based Intermediate Representation (IR), which is then emitted as valid C source code. The generated C can be compiled with `gcc` to produce a native executable.

```
Geaux source → Lexer/Parser → AST → Type Checker → [IR Lowering] → C code → gcc → binary
                                                          ↑
                                                     this project
```

## Project Structure

```
prog4_skeleton_code/
├── Absyn/                  # AST node definitions (from prior compiler phases)
│   ├── Stmt.java           # Statement nodes (IfStmt, WhileStmt, ReturnStmt, ...)
│   ├── Exp.java            # Expression nodes (BinOp, UnaryExp, AssignExp, ...)
│   └── Decl.java           # Declaration nodes (VarDecl, FunDecl, StructDecl, ...)
│
├── CodeGen/                # Code generation backend
│   ├── ir.java             # IR node definitions (Program, Function, Var, BinOp, ...)
│   ├── Visitor.java        # Visitor pattern interface for IR traversal
│   ├── ScopeManager.java   # Lexical scope management & unique variable naming
│   ├── ExprLowerer.java    # Lowers AST expressions → IR expressions
│   ├── StatementLowering.java  # Lowers AST statements → IR instructions
│   ├── Emitter.java        # Walks IR and emits C source code
│   └── Main.java           # Entry point / integration demo
│
└── lib/                    # Pre-built JARs for earlier compiler phases
    ├── prog1.jar           # Lexer
    ├── prog2_withoutAbsyn.jar  # Parser
    ├── prog3.jar           # Type checker
    └── antlr-4.13.2-complete.jar
```

## Key Design Decisions

**GOTO-based IR.** All control flow (if/while/break) is lowered to labels and unconditional/conditional gotos — the same model used by real compilers targeting C or LLVM IR. There is no loop or branch construct in the IR; the structure is entirely flat.

**All variables are global.** The generated C declares every variable at file scope. This simplifies the backend because no stack frame management is needed. Variables are renamed with unique IR names (e.g., `_x1`, `_x2`) to prevent clashing when two Geaux scopes use the same identifier.

**Visitor pattern.** The `Emitter` implements `Visitor<String>` and dispatches on each IR node type to produce the corresponding C snippet. Adding a new IR node only requires adding one method.

## How Control Flow Is Lowered

| Geaux construct | IR output |
|---|---|
| `if (c) { A } else { B }` | `if (c) goto TRUE; goto FALSE; TRUE: A goto MERGE; FALSE: B MERGE:` |
| `while (c) { B }` | `START: if (c) goto BODY; goto EXIT; BODY: B goto START; EXIT:` |
| `break` | `goto <innermost loop exit label>` |

## Example Output

Given a simple Geaux program, the emitter produces C like:

```c
#include <stdlib.h>
#include <stdio.h>

int _x1;

int main() {
    _x1 = 42;
    return _x1;
}
```

## Running the Demo

Requires **Java 17+**.

```bash
# From the project root
javac -cp lib/antlr-4.13.2-complete.jar:lib/prog3.jar \
      CodeGen/*.java Absyn/*.java

java -cp .:lib/antlr-4.13.2-complete.jar:lib/prog3.jar \
     CodeGen.Main
```

The output is valid C source that can be compiled directly:

```bash
java -cp ... CodeGen.Main > out.c && gcc out.c -o out && ./out
```

## What I Built

| Component | Responsibility |
|---|---|
| `ScopeManager` | Lexical scope stack; generates unique IR variable names; registers all variables as C globals |
| `StatementLowering` | Translates every statement class in the AST to a flat sequence of IR nodes |
| `ExprLowerer` | Translates expression nodes; handles assignments, binary/unary ops, array access, and function calls |
| `ir.java` | Full IR node hierarchy: expressions (`Var`, `Literal`, `BinOp`, `Call`, `ArrayLoad`) and statements (`Assign`, `IfStmt`, `Goto`, `Label`, `ReturnStmt`, `ArrayAlloc`) |
| `Emitter` | Visitor that walks the IR and renders each node as a C string |

## Technologies

- **Java 17** — primary implementation language
- **ANTLR 4.13** — lexer/parser generator (used in earlier phases)
- **C** — compilation target language
- **Visitor pattern** — used for both IR lowering and code emission
