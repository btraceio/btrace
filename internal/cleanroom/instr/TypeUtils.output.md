```java
package io.btrace.instr;

import static org.objectweb.asm.Opcodes.AALOAD;
import static org.objectweb.asm.Opcodes.AASTORE;
import static org.objectweb.asm.Opcodes.BALOAD;
import static org.objectweb.asm.Opcodes.BASTORE;
import static org.objectweb.asm.Opcodes.CALOAD;
import static org.objectweb.asm.Opcodes.CASTORE;
import static org.objectweb.asm.Opcodes.DALOAD;
import static org.objectweb.asm.Opcodes.DASTORE;
import static org.objectweb.asm.Opcodes.FALOAD;
import static org.objectweb.asm.Opcodes.FASTORE;
import static org.objectweb.asm.Opcodes.IALOAD;
import static org.objectweb.asm.Opcodes.IASTORE;
import static org.objectweb.asm.Opcodes.LALOAD;
import static org.objectweb.asm.Opcodes.LASTORE;
import static org.objectweb.asm.Opcodes.SALOAD;
import static org.objectweb.asm.Opcodes.SASTORE;

import org.objectweb.asm.Type;

public final class TypeUtils {
  private static final String ANYTYPE_ARRAY_DESC = "[Lio/btrace/core/types/AnyType;";

  private static final Type INT_ARRAY = Type.getType("[I");
  private static final Type LONG_ARRAY = Type.getType("[J");
  private static final Type FLOAT_ARRAY = Type.getType("[F");
  private static final Type DOUBLE_ARRAY = Type.getType("[D");
  private static final Type OBJECT_ARRAY = Type.getType("[Ljava/lang/Object;");
  private static final Type BYTE_ARRAY = Type.getType("[B");
  private static final Type CHAR_ARRAY = Type.getType("[C");
  private static final Type SHORT_ARRAY = Type.getType("[S");

  private TypeUtils() {}

  public static boolean isPrimitive(String typeDesc) {
    if (typeDesc == null || typeDesc.length() != 1) {
      return false;
    }
    switch (typeDesc.charAt(0)) {
      case 'Z':
      case 'B':
      case 'C':
      case 'S':
      case 'I':
      case 'J':
      case 'F':
      case 'D':
        return true;
      default:
        return false;
    }
  }

  public static boolean isPrimitive(Type t) {
    switch (t.getSort()) {
      case Type.BOOLEAN:
      case Type.BYTE:
      case Type.CHAR:
      case Type.SHORT:
      case Type.INT:
      case Type.LONG:
      case Type.FLOAT:
      case Type.DOUBLE:
        return true;
      default:
        return false;
    }
  }

  public static boolean isAnyType(Type t) {
    return Constants.ANYTYPE_TYPE.equals(t);
  }

  public static boolean isAnyTypeArray(Type t) {
    return t != null && ANYTYPE_ARRAY_DESC.equals(t.getDescriptor());
  }

  public static boolean isObject(Type t) {
    return Constants.OBJECT_TYPE.equals(t);
  }

  public static boolean isVoid(Type t) {
    return Type.VOID_TYPE.equals(t) || Constants.VOIDREF_TYPE.equals(t);
  }

  public static Type getArrayType(int arrayOpcode) {
    switch (arrayOpcode) {
      case IALOAD:
      case IASTORE:
        return INT_ARRAY;
      case LALOAD:
      case LASTORE:
        return LONG_ARRAY;
      case FALOAD:
      case FASTORE:
        return FLOAT_ARRAY;
      case DALOAD:
      case DASTORE:
        return DOUBLE_ARRAY;
      case AALOAD:
      case AASTORE:
        return OBJECT_ARRAY;
      case BALOAD:
      case BASTORE:
        return BYTE_ARRAY;
      case CALOAD:
      case CASTORE:
        return CHAR_ARRAY;
      case SALOAD:
      case SASTORE:
        return SHORT_ARRAY;
      default:
        throw new InstrumentationException(
            "getArrayType: unsupported array opcode " + hex(arrayOpcode));
    }
  }

  public static Type getElementType(int arrayOpcode) {
    switch (arrayOpcode) {
      case IALOAD:
      case IASTORE:
        return Type.INT_TYPE;
      case LALOAD:
      case LASTORE:
        return Type.LONG_TYPE;
      case FALOAD:
      case FASTORE:
        return Type.FLOAT_TYPE;
      case DALOAD:
      case DASTORE:
        return Type.DOUBLE_TYPE;
      case AALOAD:
      case AASTORE:
        return Constants.OBJECT_TYPE;
      case BALOAD:
      case BASTORE:
        return Type.BYTE_TYPE;
      case CALOAD:
      case CASTORE:
        return Type.CHAR_TYPE;
      case SALOAD:
      case SASTORE:
        return Type.SHORT_TYPE;
      default:
        throw new InstrumentationException(
            "getElementType: unsupported array opcode " + hex(arrayOpcode));
    }
  }

  public static String declarationToDescriptor(String decl) {
    int open = decl.indexOf('(');
    int close = decl.indexOf(')');
    if (open < 0 || close < 0) {
      throw new IllegalArgumentException("Invalid method declaration: " + decl);
    }
    if (close < open) {
      throw new IllegalArgumentException("Invalid method declaration: " + decl);
    }
    String retType = decl.substring(0, open).trim();
    if (retType.isEmpty()) {
      throw new IllegalArgumentException("Missing return type in declaration: " + decl);
    }
    String params = decl.substring(open + 1, close);
    StringBuilder sb = new StringBuilder("(");
    for (String piece : params.split(",", -1)) {
      if (piece.isEmpty()) {
        continue;
      }
      String p = piece.trim();
      if (p.isEmpty()) {
        throw new IllegalArgumentException("Empty parameter type in declaration: " + decl);
      }
      sb.append(typeNameToDescriptor(p));
    }
    sb.append(')').append(typeNameToDescriptor(retType));
    return sb.toString();
  }

  public static String descriptorToSimplified(String desc, String owner, String name) {
    Type result;
    Type[] args;
    if (desc.indexOf('(') >= 0) {
      result = Type.getReturnType(desc);
      args = Type.getArgumentTypes(desc);
    } else {
      String resultDesc = isPrimitive(desc) ? desc : Type.getType(desc).getDescriptor();
      result = Type.getType(resultDesc);
      args = new Type[0];
    }
    StringBuilder sb = new StringBuilder();
    sb.append(getJavaType(result.getDescriptor()))
        .append(' ')
        .append(owner.replace('/', '.'))
        .append('#')
        .append(name);
    if (args.length > 0) {
      sb.append('(');
      for (int i = 0; i < args.length; i++) {
        if (i > 0) {
          sb.append(", ");
        }
        sb.append(getJavaType(args[i].getDescriptor()));
      }
      sb.append(')');
    }
    return sb.toString();
  }

  public static String getJavaType(String desc) {
    int d = desc.lastIndexOf('[') + 1;
    String rest = desc.substring(d);
    String base;
    if (rest.startsWith("L")) {
      base = rest.length() >= 2 ? rest.substring(1, rest.length() - 1).replace('/', '.') : "";
    } else {
      String kw = letterToKeyword(rest);
      base = kw != null ? kw : rest;
    }
    StringBuilder sb = new StringBuilder(base);
    for (int i = 0; i < d; i++) {
      sb.append("[]");
    }
    return sb.toString();
  }

  private static String typeNameToDescriptor(String typeName) {
    String letter = keywordToLetter(typeName);
    if (letter != null) {
      return letter;
    }
    int n = 0;
    int idx = typeName.indexOf("[]");
    while (idx >= 0) {
      n++;
      idx = typeName.indexOf("[]", idx + 2);
    }
    String base = typeName.substring(0, typeName.length() - 2 * n);
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < n; i++) {
      sb.append('[');
    }
    String baseLetter = keywordToLetter(base);
    if (baseLetter != null) {
      sb.append(baseLetter);
    } else {
      sb.append('L').append(base.replace('.', '/')).append(';');
    }
    return sb.toString();
  }

  private static String keywordToLetter(String kw) {
    switch (kw) {
      case "boolean":
        return "Z";
      case "byte":
        return "B";
      case "char":
        return "C";
      case "short":
        return "S";
      case "int":
        return "I";
      case "long":
        return "J";
      case "float":
        return "F";
      case "double":
        return "D";
      case "void":
        return "V";
      default:
        return null;
    }
  }

  private static String letterToKeyword(String letter) {
    switch (letter) {
      case "Z":
        return "boolean";
      case "B":
        return "byte";
      case "C":
        return "char";
      case "S":
        return "short";
      case "I":
        return "int";
      case "J":
        return "long";
      case "F":
        return "float";
      case "D":
        return "double";
      case "V":
        return "void";
      default:
        return null;
    }
  }

  private static String hex(int opcode) {
    return String.format("0x%02X", opcode);
  }
}
```

- The exception message reads `<methodName>: unsupported array opcode 0xNN`, built with `String.format("0x%02X", ...)`.
- `declarationToDescriptor` also throws `IllegalArgumentException` when the first `)` comes before the first `(`, because the parameter list cannot be extracted in that case.
- `getJavaType`: if what is left starts with `L` but is only one character long, the base becomes an empty string. This avoids an index error.
- `descriptorToSimplified` (field case): the field descriptor is passed through `isPrimitive(desc)`. A one-letter primitive is used as it is; anything else, `V` included, goes through `Type.getType(desc).getDescriptor()`, which gives the same result for `V`.
- Commas are split with `split(",", -1)`, so completely empty pieces, including trailing ones, are skipped explicitly.
