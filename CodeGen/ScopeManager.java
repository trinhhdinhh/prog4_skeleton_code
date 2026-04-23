package CodeGen;

import java.util.HashMap;
import java.util.Map;
import java.util.Stack;

public class ScopeManager {

    private Program program;

    // Stack of scopes (supports blocks, ifs, loops, functions)
    private Stack<Map<String, Var>> scopes = new Stack<>();

    public ScopeManager(Program program) {
        this.program = program;

        // global scope
        scopes.push(new HashMap<>());
    }

    /*
     * Enter a new scope:
     * - function body
     * - block { }
     * - if / while
     */
    public void enterScope() {
        scopes.push(new HashMap<>());
    }

    /*
     * Exit current scope
     */
    public void exitScope() {
        if (scopes.size() == 1) {
            throw new RuntimeException("Cannot exit global scope");
        }
        scopes.pop();
    }

    /*
     * Declare a variable in current scope
     *
     * Responsibilities:
     * 1. Generate unique IR-safe name
     * 2. Store in current scope
     * 3. Add to globals ONLY if top-level scope
     */
    public Var declare(String name, Type type) {

        // generate unique IR variable name
        Var v = new Var(program.getUniqueVarName(), type);

        // store in current scope
        scopes.peek().put(name, v);

        // only true globals go into program.globals
        if (scopes.size() == 1) {
            program.globals.add(v);
        }

        return v;
    }

    /*
     * Lookup variable from innermost → outermost scope
     */
    public Var lookup(String name) {

        for (int i = scopes.size() - 1; i >= 0; i--) {
            Map<String, Var> scope = scopes.get(i);

            if (scope.containsKey(name)) {
                return scope.get(name);
            }
        }

        throw new RuntimeException("Undefined variable: " + name);
    }

    /*
     * Optional helper (VERY useful for AST lowering later)
     * Checks if variable exists in current scope only
     */
    public boolean existsInCurrentScope(String name) {
        return scopes.peek().containsKey(name);
    }
}