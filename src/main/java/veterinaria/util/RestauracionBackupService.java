package veterinaria.util;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import veterinaria.config.PersistenceConfig;

/**
 * Recuperación aislada: crea una base nueva y ejecuta el SQL con una cuenta
 * temporal limitada a esa base, nunca con las credenciales administrativas.
 * No permite sustituir la base activa ni reutilizar una base existente.
 */
public final class RestauracionBackupService {
    private RestauracionBackupService(){}
    public record Resultado(String base,int tablas){}
    public static boolean autorizado(){
        var s=SesionUsuario.getInstancia();
        return s!=null&&s.getUsuario()!=null&&s.getUsuario().isActivo()&&s.isAdministrador();
    }
    static String nuevoNombre(){
        // Solo caracteres alfanuméricos: evita comodines de GRANT (%, _).
        return "vetprorestore"+LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))+
            UUID.randomUUID().toString().replace("-","").substring(0,10);
    }
    public static Resultado restaurarEnPrueba(Path archivo)throws IOException,InterruptedException{
        if(!autorizado())throw new SecurityException("La restauración está reservada al administrador.");
        BackupUtil.validarArchivoRespaldo(archivo);
        var db=BackupUtil.conexion();
        String base=nuevoNombre();
        String usuario="vpr"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        String clave=UUID.randomUUID().toString().replace("-","")+UUID.randomUUID().toString().replace("-","");
        String cuenta="'"+usuario+"'@'%'";
        boolean creada=false,cuentaCreada=false,completa=false;
        int tablas=0;
        try(Connection admin=DriverManager.getConnection(PersistenceConfig.getDbUrl(),PersistenceConfig.getDbUser(),PersistenceConfig.getDbPassword());
            Statement st=admin.createStatement()){
            try{
                st.executeUpdate("CREATE DATABASE "+base+" CHARACTER SET utf8mb4");creada=true;
                st.executeUpdate("CREATE USER "+cuenta+" IDENTIFIED BY '"+clave+"'");cuentaCreada=true;
                // No se concede FILE, SUPER, CREATE USER ni privilegios globales.
                st.executeUpdate("GRANT ALL PRIVILEGES ON "+base+".* TO "+cuenta);
                List<String> args=BackupUtil.comando(BackupUtil.resolverBinario(false),db,usuario);
                args.addAll(List.of("--binary-mode=1","--local-infile=0","--database="+base));
                BackupUtil.ejecutar(args,clave,archivo,null,"restaurar la copia en la base de prueba");
                try(PreparedStatement ver=admin.prepareStatement("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=? AND table_type='BASE TABLE'")){
                    ver.setString(1,base);try(ResultSet rs=ver.executeQuery()){if(rs.next())tablas=rs.getInt(1);}
                }
                if(tablas==0)throw new IOException("El respaldo no contiene tablas recuperables.");
                completa=true;
            }finally{
                SQLException limpieza=null;
                if(cuentaCreada)try{st.executeUpdate("DROP USER "+cuenta);}catch(SQLException ex){limpieza=ex;}
                if(creada&&!completa)try{st.executeUpdate("DROP DATABASE "+base);}catch(SQLException ex){if(limpieza==null)limpieza=ex;else limpieza.addSuppressed(ex);}
                if(limpieza!=null)throw new IOException("No se pudo completar la limpieza de la recuperación. Revisá la base de prueba "+base+" y la cuenta temporal "+usuario+" en MySQL.",limpieza);
            }
        }catch(SQLException ex){
            // No incluir el SQL de CREATE USER ni la clave en mensajes visibles.
            throw new IOException("MySQL no permitió preparar o verificar la restauración aislada. Se necesitan permisos para crear una base y una cuenta temporal. Código: "+ex.getErrorCode()+".");
        }
        return new Resultado(base,tablas);
    }
}
