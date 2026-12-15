package veterinaria.util;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import veterinaria.config.PersistenceConfig;

/** Respaldo con la conexión real del sistema; no se ejecuta mediante un shell. */
public final class BackupUtil {
    private static final long TIMEOUT_MINUTOS=10;
    private BackupUtil(){}
    static record Conexion(String host,int puerto,String base,String usuario){}
    static Conexion conexion() throws IOException {
        try{
            String jdbc=PersistenceConfig.getDbUrl();
            if(jdbc==null||!jdbc.startsWith("jdbc:mysql://"))throw new IllegalArgumentException();
            URI uri=URI.create(jdbc.substring(5));
            String base=uri.getPath()==null?"":uri.getPath().replaceFirst("^/","");
            String usuario=PersistenceConfig.getDbUser();
            if(uri.getHost()==null||!base.matches("[A-Za-z0-9_]{1,64}")||usuario==null||usuario.isBlank())throw new IllegalArgumentException();
            return new Conexion(uri.getHost(),uri.getPort()>0?uri.getPort():3306,base,usuario);
        }catch(RuntimeException ex){throw new IOException("La configuración MySQL no es válida para el respaldo.",ex);}
    }
    public static String getBaseActual()throws IOException{return conexion().base();}
    public static Path resolverCarpeta(){
        String p=PersistenceConfig.getBackupDir();
        return p.isBlank()?Path.of(System.getProperty("user.home"),".vetpro","backups"):Path.of(p);
    }
    private static boolean windows(){return System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("win");}
    static String resolverBinario(boolean dump){
        String configurado=dump?PersistenceConfig.getMysqldumpPath():PersistenceConfig.getMysqlClientPath();
        if(!configurado.isBlank())return configurado;
        String nombre=(dump?"mysqldump":"mysql")+(windows()?".exe":"");
        if(!dump){
            String d=PersistenceConfig.getMysqldumpPath();
            if(!d.isBlank()){
                Path padre=Path.of(d).toAbsolutePath().getParent();
                if(padre!=null&&Files.isRegularFile(padre.resolve(nombre)))return padre.resolve(nombre).toString();
            }
        }
        if(windows()){
            Path xampp=Path.of("C:\\xampp\\mysql\\bin",nombre);
            if(Files.isRegularFile(xampp))return xampp.toString();
        }
        return nombre;
    }
    static List<String> comando(String ejecutable,Conexion db,String usuario){
        return new ArrayList<>(List.of(ejecutable,"--no-defaults","--protocol=TCP","--host="+db.host(),"--port="+db.puerto(),"--user="+usuario,"--default-character-set=utf8mb4"));
    }
    static void ejecutar(List<String> args,String password,Path entrada,Path salida,String accion)throws IOException,InterruptedException{
        ProcessBuilder procesoBuilder=new ProcessBuilder(args);
        procesoBuilder.environment().remove("MYSQL_PWD");
        if(password!=null&&!password.isEmpty())procesoBuilder.environment().put("MYSQL_PWD", password);
        procesoBuilder.redirectError(ProcessBuilder.Redirect.DISCARD);
        procesoBuilder.redirectOutput(salida==null?ProcessBuilder.Redirect.DISCARD:ProcessBuilder.Redirect.to(salida.toFile()));
        if(entrada!=null)procesoBuilder.redirectInput(entrada.toFile());
        Process p;
        try{p=procesoBuilder.start();}catch(IOException ex){throw new IOException("No se pudo iniciar "+args.get(0)+". Verificá la ruta de las herramientas MySQL/XAMPP.",ex);}
        try{
            if(entrada==null)p.getOutputStream().close();
            if(!p.waitFor(TIMEOUT_MINUTOS,TimeUnit.MINUTES))throw new IOException("Se agotó el tiempo para "+accion+".");
            if(p.exitValue()!=0)throw new IOException("No se pudo "+accion+" (código "+p.exitValue()+"). Revisá los permisos, el archivo y la compatibilidad de MySQL.");
        }finally{
            if(p.isAlive()){p.destroyForcibly();p.waitFor();}
        }
    }
    public static String generarBackup()throws IOException,InterruptedException{return generarBackup(resolverCarpeta());}
    public static String generarBackup(Path destino)throws IOException,InterruptedException{
        if(destino==null)throw new IllegalArgumentException("Falta la carpeta de destino.");
        Files.createDirectories(destino);
        Conexion db=conexion();
        String fecha=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS"));
        Path salida=destino.resolve("VetPRO_Backup_"+db.base()+"_"+fecha+"_"+UUID.randomUUID().toString().substring(0,8)+".sql");
        Path parcial=Files.createTempFile(destino,".vetpro-",".partial");
        try{
            List<String> args=comando(resolverBinario(true),db,db.usuario());
            args.addAll(List.of("--single-transaction","--routines","--triggers",db.base()));
            ejecutar(args,PersistenceConfig.getDbPassword(),null,parcial,"generar la copia de seguridad");
            if(Files.size(parcial)==0)throw new IOException("La copia quedó vacía.");
            Files.move(parcial,salida);
            return salida.toAbsolutePath().toString();
        }finally{Files.deleteIfExists(parcial);}
    }
    public static void validarArchivoRespaldo(Path archivo)throws IOException{
        if(archivo==null||!Files.isRegularFile(archivo)||!Files.isReadable(archivo)||Files.size(archivo)==0)
            throw new IOException("Seleccioná un archivo de respaldo existente y no vacío.");
        if(!archivo.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".sql"))
            throw new IOException("El respaldo debe tener extensión .sql.");
        String cabecera;
        try(InputStream in=Files.newInputStream(archivo)){cabecera=new String(in.readNBytes(8192),StandardCharsets.UTF_8);}
        if(!cabecera.contains("MySQL dump")&&!cabecera.contains("MariaDB dump")&&!cabecera.contains("phpMyAdmin SQL Dump"))
            throw new IOException("No se reconoce el formato del respaldo MySQL/MariaDB.");
    }
}
