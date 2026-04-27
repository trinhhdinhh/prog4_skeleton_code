package CodeGen;

import java.util.Stack;

/**
 * Translates Absyn statement nodes into flat IR instructions.
 * All output is appended to currentFunction.instr in order.
 * The Emitter then walks that list to produce C code.
 */
public class StatementLowering {

    private Program program;           // used to generate unique label names
    private Function currentFunction;  // instruction list we append to
    private ScopeManager scope;        // variable name resolution across scopes
    private ExpressionLowering exprLowering; // Person 3 — lowers expressions to IRExpr

    // Tracks the exit label of every enclosing while loop.
    // break; peeks the top to know where to jump.
    // A stack handles nested loops correctly.
    private Stack<String> breakLabelStack = new Stack<>();

    public StatementLowering(Program program, Function currentFunction,
                             ScopeManager scope, ExpressionLowering exprLowering) {
        this.program = program;
        this.currentFunction = currentFunction;
        this.scope = scope;
        this.exprLowering = exprLowering;
    }

    // Entry point — routes each statement to the correct handler.
    // Person 1 calls this for every Stmt node. VarDecl is a Decl (not a Stmt)
    // so it is handled directly inside lowerCompStmt, not here.
    public void lowerStmt(Absyn.Stmt stmt) {
        if (stmt instanceof Absyn.CompStmt) {
            lowerCompStmt((Absyn.CompStmt) stmt);

        } else if (stmt instanceof Absyn.ExprStmt) {
            lowerExprStmt((Absyn.ExprStmt) stmt);

        } else if (stmt instanceof Absyn.ReturnStmt) {
            lowerReturnStmt((Absyn.ReturnStmt) stmt);

        } else if (stmt instanceof Absyn.WhileStmt) {
            lowerWhileStmt((Absyn.WhileStmt) stmt);

        } else if (stmt instanceof Absyn.IfStmt) {
            lowerIfStmt((Absyn.IfStmt) stmt);

        } else if (stmt instanceof Absyn.BreakStmt) {
            lowerBreakStmt((Absyn.BreakStmt) stmt);

        } else if (stmt instanceof Absyn.EmptyStmt) {
            // lone semicolon — nothing to emit

        } else {
            throw new RuntimeException("Unknown statement: " + stmt.getClass().getName());
        }
    }

    // var int x = 5;
    // Registers the variable in scope (gets renamed to _x1 etc.) and emits
    // an Assign if there is an initializer. Skips Assign if no initializer —
    // C zeroes globals automatically.
    private void lowerVarDecl(Absyn.VarDecl node) {
        CodeGen.Type irType = mapType(node.type);
        Var target = scope.declare(node.name, irType);
        if (!(node.init instanceof Absyn.EmptyExp)) {
            IRExpr value = exprLowering.lowerExpr(node.init);
            currentFunction.instr.add(new Assign(target, value));
        }
    }

    // { var int y = 2; y = y + 1; }
    // Opens a scope, lowers all declarations then all statements, closes scope.
    // No IR node for a block — scopes only matter for name resolution.
    private void lowerCompStmt(Absyn.CompStmt node) {
        scope.enterScope();
        for (Absyn.Decl d : node.decl_list.list) {
            if (d instanceof Absyn.VarDecl) {
                lowerVarDecl((Absyn.VarDecl) d);
            }
        }
        for (Absyn.Stmt s : node.stmt_list.list) {
            lowerStmt(s);
        }
        scope.exitScope();
    }

    // x = x + 1;  or  printf("hi");
    // Delegates entirely to Person 3 — they push the IR nodes for side-effecting expressions.
    private void lowerExprStmt(Absyn.ExprStmt node) {
        exprLowering.lowerExpr(node.expression);
    }

    // return x;
    // Lowers the return expression then emits a ReturnStmt IR node.
    private void lowerReturnStmt(Absyn.ReturnStmt node) {
        IRExpr value = exprLowering.lowerExpr(node.expression);
        currentFunction.instr.add(new ReturnStmt(value));
    }

    // while (x < 5) { ... }
    // IR has no loop construct — built from labels and gotos:
    //   LOOP_START:
    //   if (cond) goto LOOP_BODY; goto LOOP_EXIT;
    //   LOOP_BODY: ... body ... goto LOOP_START;
    //   LOOP_EXIT:
    private void lowerWhileStmt(Absyn.WhileStmt node) {
        String loopStart = program.getUniqueLabelName();
        String loopBody  = program.getUniqueLabelName();
        String loopExit  = program.getUniqueLabelName();

        breakLabelStack.push(loopExit); // so break; knows where to jump

        currentFunction.instr.add(new Label(loopStart));

        IRExpr cond = exprLowering.lowerExpr(node.expression);
        currentFunction.instr.add(new IfStmt(cond, loopBody, loopExit));

        currentFunction.instr.add(new Label(loopBody));
        lowerStmt(node.statement);

        currentFunction.instr.add(new Goto(loopStart));
        currentFunction.instr.add(new Label(loopExit));

        breakLabelStack.pop();
    }

    // if (x < 5) { ... } else { ... }
    // With else (3 labels):    TRUE: ...then... goto MERGE;  FALSE: ...else...  MERGE:
    // Without else (2 labels): TRUE: ...then...  MERGE:
    // No else is detected when else_statement is an EmptyStmt.
    private void lowerIfStmt(Absyn.IfStmt node) {
        boolean hasElse = !(node.else_statement instanceof Absyn.EmptyStmt);

        IRExpr cond = exprLowering.lowerExpr(node.expression);

        if (hasElse) {
            String trueBranch  = program.getUniqueLabelName();
            String falseBranch = program.getUniqueLabelName();
            String merge       = program.getUniqueLabelName();

            currentFunction.instr.add(new IfStmt(cond, trueBranch, falseBranch));

            currentFunction.instr.add(new Label(trueBranch));
            lowerStmt(node.if_statement);
            currentFunction.instr.add(new Goto(merge));

            currentFunction.instr.add(new Label(falseBranch));
            lowerStmt(node.else_statement);

            currentFunction.instr.add(new Label(merge));

        } else {
            String trueBranch = program.getUniqueLabelName();
            String merge      = program.getUniqueLabelName();

            currentFunction.instr.add(new IfStmt(cond, trueBranch, merge));

            currentFunction.instr.add(new Label(trueBranch));
            lowerStmt(node.if_statement);

            currentFunction.instr.add(new Label(merge));
        }
    }

    // Jumps to the exit label of the innermost enclosing loop.
    // Uses peek() not pop() — the loop is still open, lowerWhileStmt pops later.
    private void lowerBreakStmt(Absyn.BreakStmt node) {
        if (breakLabelStack.isEmpty()) {
            throw new RuntimeException("break used outside of a loop at position " + node.pos);
        }
        currentFunction.instr.add(new Goto(breakLabelStack.peek()));
    }

    // Converts an Absyn.Type (parser output) to a CodeGen.Type (IR enum).
    // "int"    → INT,  "int" with * or [] → INTARRAY,  "string" → STRING
    private CodeGen.Type mapType(Absyn.Type absynType) {
        if (absynType.name.equals("string")) {
            return CodeGen.Type.STRING;
        }
        if (absynType.name.equals("int")) {
            if (absynType.pointerCount > 0 || !absynType.brackets.list.isEmpty()) {
                return CodeGen.Type.INTARRAY;
            }
            return CodeGen.Type.INT;
        }
        throw new RuntimeException("Unknown type: " + absynType.name);
    }
}
