package CodeGen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class ExprLowerer {
    private final Map<String, Var> scope;
    private final Function currentFunction;

    public ExprLowerer(Map<String, Var> scope, Function currentFunction) {
        this.scope = scope;
        this.currentFunction = currentFunction;
    }

    public IRExpr decLit(int value) {
        return new Literal(value, Type.INT);
    }

    public IRExpr strLit(String value) {
        return new Literal(value, Type.STRING);
    }

    public IRExpr id(String name) {
        Var v = scope.get(name);

        if (v == null) {
            throw new RuntimeException("Undefined variable: " + name);
        }

        return v;
    }

    public IRExpr binOp(String op, IRExpr left, IRExpr right) {
        return new BinOp(lowerBinOpToken(op), left, right, Type.INT);
    }

    public IRExpr unaryOp(String op, IRExpr expr) {
        return new UnaryOp(lowerUnaryToken(op), expr, Type.INT);
    }

    public IRExpr assign(String targetName, IRExpr value) {
        Var target = scope.get(targetName);

        if (target == null) {
            throw new RuntimeException("Undefined assignment target: " + targetName);
        }

        currentFunction.instr.add(new Assign(target, value));
        return value;
    }

    public IRExpr arrayLoad(String arrayName, IRExpr index) {
        Var array = scope.get(arrayName);

        if (array == null) {
            throw new RuntimeException("Undefined array: " + arrayName);
        }

        return new ArrayLoad(array, index, Type.INT);
    }

    public IRExpr arrayStore(String arrayName, IRExpr index, IRExpr value) {
        Var array = scope.get(arrayName);

        if (array == null) {
            throw new RuntimeException("Undefined array assignment target: " + arrayName);
        }

        currentFunction.instr.add(new ArrayStore(array, index, value));
        return value;
    }

    public IRExpr call(String functionName, Type returnType) {
        return new Call(functionName, returnType);
    }

    public void printf(String format, List<IRExpr> args) {
        currentFunction.instr.add(new Printf(format, args));
    }

    public void printf(String format, IRExpr arg) {
        ArrayList<IRExpr> args = new ArrayList<>();
        args.add(arg);
        printf(format, args);
    }

    private String lowerBinOpToken(String op) {
        switch (op) {
            case "+":
                return "+";
            case "-":
                return "-";
            case "*":
                return "*";
            case "/":
                return "/";
            case "%":
                return "%";
            case "<":
                return "<";
            case "<=":
                return "<=";
            case ">":
                return ">";
            case ">=":
                return ">=";
            case "==":
                return "==";
            case "!=":
                return "!=";
            case "&&":
                return "&&";
            case "||":
                return "||";
            default:
                throw new RuntimeException("Unknown binary operator: " + op);
        }
    }

    private String lowerUnaryToken(String op) {
        switch (op) {
            case "-":
                return "-";
            case "!":
                return "!";
            case "~":
                return "~";
            default:
                throw new RuntimeException("Unknown unary operator: " + op);
        }
    }

    public static void selfTest() {
        Program program = new Program();
        Function function = new Function("main", "int");

        Map<String, Var> scope = new HashMap<>();

        Var x = new Var(program.getUniqueVarName(), Type.INT);
        Var y = new Var(program.getUniqueVarName(), Type.INT);
        Var arr = new Var(program.getUniqueVarName(), Type.INTARRAY);

        scope.put("x", x);
        scope.put("y", y);
        scope.put("arr", arr);

        program.globals.add(x);
        program.globals.add(y);
        program.globals.add(arr);
        program.funcs.add(function);

        ExprLowerer lowerer = new ExprLowerer(scope, function);

        IRExpr five = lowerer.decLit(5);
        IRExpr ten = lowerer.decLit(10);

        lowerer.assign("x", five);
        lowerer.assign("y", lowerer.binOp("+", lowerer.id("x"), ten));
        lowerer.arrayStore("arr", lowerer.decLit(0), lowerer.id("y"));
        lowerer.printf("x = %d\\n", lowerer.id("x"));

        function.instr.add(new ReturnStmt(lowerer.id("x")));

        Emitter.ProgramEmitter emitter =
            new Emitter.ProgramEmitter(program.globals, program.funcs);

        System.out.println(emitter.emitProgram());
    }
}