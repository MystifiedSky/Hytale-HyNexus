package io.github.mystifiedsky.hynexus;

import org.gradle.api.*;
import java.util.*;

public class HytaleExtension {
    final ManifestSpec manifest;
    final NamedDomainObjectContainer<RunSpec> runs;
    public HytaleExtension(Project project) {
        manifest=project.getObjects().newInstance(ManifestSpec.class);
        runs=project.getObjects().domainObjectContainer(RunSpec.class,RunSpec::new);
        runs.create("server");
    }
    public void manifest(Action<? super ManifestSpec> block) {block.execute(manifest);}
    public void runs(Action<? super NamedDomainObjectContainer<RunSpec>> block) {block.execute(runs);}
    public NamedDomainObjectContainer<RunSpec> getRuns() {return runs;}

    public static class RunSpec implements Named {
        private final String name;
        final List<String> args=new ArrayList<>(),jvmArgs=new ArrayList<>();
        final Map<String,String> env=new LinkedHashMap<>();
        private int port=5520;
        public RunSpec(String name) {
            if (!name.matches("[A-Za-z][a-zA-Z0-9_]{0,39}")) throw new IllegalArgumentException("Invalid run name");
            this.name=name;
        }
        public String getName() { return name; }
        public void arg(String value) {
            if (value.startsWith("--bind") || value.startsWith("-b") || value.startsWith("--auth-mode") ||
                    value.startsWith("--assets") || value.contains("token")) throw new IllegalArgumentException("Reserved server option");
            args.add(value);
        }
        public void jvmArg(String value) {
            if (!value.startsWith("-") || value.contains("jdwp") || value.startsWith("-javaagent"))
                throw new IllegalArgumentException("Use IntelliJ Debug for loopback debugging");
            jvmArgs.add(value);
        }
        public void environment(String key,String value) {env.put(key,value);}
        public void setPort(int port) {this.port=port;}
        public int getPort() {return port;}
    }

    public static class Author {
        final Map<String,String> fields=new LinkedHashMap<>();
        public void name(String value) { fields.put("Name",value); }
        public void email(String value) { fields.put("Email",value); }
        public void url(String value) { fields.put("Url",value); }
    }
    public static class ManifestSpec {
        final Map<String,Object> fields=new LinkedHashMap<>();
        final List<Map<String,String>> authors=new ArrayList<>();
        final Map<String,String> required=new TreeMap<>(),optional=new TreeMap<>(),before=new TreeMap<>();
        public void identifier(String name,String group) {fields.put("Group",group);fields.put("Name",name);}
        public void version(String value) {fields.put("Version",value);}
        public void main(String value) {fields.put("Main",value);}
        public void description(String value) {fields.put("Description",value);}
        public void website(String value) {fields.put("Website",value);}
        public void serverVersion(String value) {fields.put("ServerVersion",value);}
        public void disableByDefault(boolean value) {fields.put("DisabledByDefault",value);}
        public void includesAssetPack(boolean value) {fields.put("IncludesAssetPack",value);}
        public void dependency(String group,String name,String version) {required.put(group+":"+name,version);}
        public void optionalDependency(String group,String name,String version) {optional.put(group+":"+name,version);}
        public void loadBefore(String group,String name,String version) {before.put(group+":"+name,version);}
        public void author(Action<? super Author> block) {
            var author=new Author();
            block.execute(author);
            authors.add(author.fields);
        }
        String render(Project project) {
            var values=new LinkedHashMap<String,Object>();
            values.put("Group",project.getGroup().toString());
            values.put("Name",project.getName());
            values.put("Version",project.getVersion().toString());
            values.put("ServerVersion","*");
            values.put("IncludesAssetPack",true);
            if (project.getDescription()!=null) values.put("Description",project.getDescription());
            if (!authors.isEmpty()) values.put("Authors",authors);
            if (!required.isEmpty()) values.put("Dependencies",required);
            if (!optional.isEmpty()) values.put("OptionalDependencies",optional);
            if (!before.isEmpty()) values.put("LoadBefore",before);
            values.putAll(fields);
            return groovy.json.JsonOutput.prettyPrint(groovy.json.JsonOutput.toJson(values));
        }
    }
}
