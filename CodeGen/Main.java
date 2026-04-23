package CodeGen;

public class Main {

    public static void main(String[] args) {

        Program program = new Program();

        ScopeManager scope = new ScopeManager(program);

        Function mainFunc = new Function("main", "int");

        program.funcs.add(mainFunc);

        // 🔥 ENTER FUNCTION SCOPE (critical fix)
        scope.enterScope();

        /*
         * Declare variable inside function scope
         */
        Var x = scope.declare("x", Type.INT);

        /*
         * IR:
         * x = 42;
         * return x;
         */
        mainFunc.instr.add(
                new Assign(x, new Literal(42, Type.INT))
        );

        mainFunc.instr.add(
                new ReturnStmt(x)
        );

        // 🔥 EXIT FUNCTION SCOPE (critical fix)
        scope.exitScope();

        Emitter.ProgramEmitter emitter =
                new Emitter.ProgramEmitter(program.globals, program.funcs);

        System.out.println(emitter.emitProgram());
    }
}