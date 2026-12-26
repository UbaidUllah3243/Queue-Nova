import java.nio.file.*;
import java.util.*;
import javax.tools.*;
import com.sun.source.util.JavacTask;
public class ParseJava {
 public static void main(String[] args) throws Exception {
  var compiler=ToolProvider.getSystemJavaCompiler();
  var diagnostics=new DiagnosticCollector<JavaFileObject>();
  try(var fm=compiler.getStandardFileManager(diagnostics,null,java.nio.charset.StandardCharsets.UTF_8);
      var stream=Files.walk(Path.of(args[0]))) {
    var paths=stream.filter(p->p.toString().endsWith(".java")).toList();
    var task=(JavacTask)compiler.getTask(null,fm,diagnostics,List.of("-source","11","-proc:none"),null,fm.getJavaFileObjectsFromPaths(paths));
    int count=0;for(var tree:task.parse())count++;
    long errors=diagnostics.getDiagnostics().stream().filter(d->d.getKind()==Diagnostic.Kind.ERROR).count();
    for(var d:diagnostics.getDiagnostics())System.out.println(d);
    System.out.printf("Parsed %d Java files; %d syntax errors.%n",count,errors);
    if(errors>0)System.exit(1);
  }
 }
}
