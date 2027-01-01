package de.jost_net.JVerein.gui.control;

import java.rmi.RemoteException;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.parts.ButtonRtoL;
import de.jost_net.JVerein.rmi.DBSupport;
import de.jost_net.JVerein.server.DBSupportH2Impl;
import de.jost_net.JVerein.server.DBSupportH2v2Impl;
import de.jost_net.JVerein.server.DBSupportMySqlImpl;
import de.jost_net.JVerein.server.MigratDatabase;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.PasswordInput;
import de.willuhn.jameica.gui.input.SelectInput;
import de.willuhn.jameica.gui.input.TextInput;
import de.willuhn.util.ApplicationException;

public class DBControl extends AbstractDetailControl
{

  private SelectInput dbArt;

  private TextInput port;

  private TextInput datenbank;

  private TextInput server;

  private TextInput benutzer;

  private TextInput password;

  private DBSupport dbSupport;

  public enum DBType
  {
    H2("H2 1.x (Veraltet)", DBSupportH2Impl.class),
    H2V2("H2 Version 2", DBSupportH2v2Impl.class),
    MYSQL("MySQL / MariaDB", DBSupportMySqlImpl.class);

    private final String name;

    private final Class<? extends DBSupport> clazz;

    DBType(String name, Class<? extends DBSupport> clazz)
    {
      this.name = name;
      this.clazz = clazz;
    }

    public Class<? extends DBSupport> getDBSupportClass()
    {
      return clazz;
    }

    @Override
    public String toString()
    {
      return name;
    }

    public static DBType getByClass(Class<? extends DBSupport> clazz)
    {
      for (DBType type : values())
      {
        if (type.getDBSupportClass().equals(clazz))
        {
          return type;
        }
      }
      return null;
    }
  }

  public DBControl(AbstractView view)
  {
    super(view);
  }

  public Input getDBArt()
  {
    if (dbArt != null)
    {
      return dbArt;
    }
    dbArt = new SelectInput(DBType.values(), null);
    dbArt.setPleaseChoose("Bitte auswählen");
    dbArt.setName("DB-Art");
    dbArt.addListener(e -> updateDBType());
    return dbArt;
  }

  public Input getPort()
  {
    if (port != null)
    {
      return port;
    }
    port = new TextInput("", 35);
    port.setName("Port");
    return port;
  }

  public Input getDatenbank()
  {
    if (datenbank != null)
    {
      return datenbank;
    }
    datenbank = new TextInput("", 35);
    datenbank.setName("Datenbank");
    return datenbank;
  }

  public Input getServer()
  {
    if (server != null)
    {
      return server;
    }
    server = new TextInput("", 35);
    server.setName("Server");
    return server;
  }

  public Input getBenutzer()
  {
    if (benutzer != null)
    {
      return benutzer;
    }
    benutzer = new TextInput("", 35);
    benutzer.setName("Benutzer");
    return benutzer;
  }

  public Input getPasswort()
  {
    if (password != null)
    {
      return password;
    }
    password = new PasswordInput("");
    password.setName("Passwort");
    return password;
  }

  public ButtonRtoL getMigrateButton()
  {
    return new ButtonRtoL("Migration starten", c -> {

      if (dbSupport == null)
      {
        throw new ApplicationException("Datenbank-Art auswählen.");
      }
      dbSupport.setJdbcServer((String) getServer().getValue());
      dbSupport.setJdbcPort((String) getPort().getValue());
      dbSupport.setJdbcDatenbank((String) getDatenbank().getValue());
      dbSupport.setJdbcBenutzer((String) getBenutzer().getValue());
      dbSupport.setJdbcPasswort((String) getPasswort().getValue());

      MigratDatabase.start(dbSupport);
    }, null, false, "walking.png");
  }

  private void updateDBType()
  {
    DBType type = (DBType) dbArt.getValue();

    if (type == null)
    {
      dbSupport = null;
      return;
    }
    dbSupport = createDBSupport(type);

    getServer().setValue(dbSupport.getServer());
    getPort().setValue(dbSupport.getJdbcPort());
    getDatenbank().setValue(dbSupport.getJdbcDatenbank());
    getBenutzer().setValue(dbSupport.getJdbcUsername());
    getPasswort().setValue(dbSupport.getJdbcPassword());

    boolean network = type == DBType.MYSQL;

    getPort().setMandatory(network);
    getPort().setEnabled(network);

    getDatenbank().setMandatory(network);
    getDatenbank().setEnabled(network);

    getServer().setMandatory(network);
    getServer().setEnabled(network);

    getBenutzer().setMandatory(network);
    getBenutzer().setEnabled(network);

    getPasswort().setMandatory(network);
    getPasswort().setEnabled(network);
  }

  private DBSupport createDBSupport(DBType type)
  {
    try
    {
      return type.getDBSupportClass().getDeclaredConstructor().newInstance();
    }
    catch (Exception e)
    {
      throw new RuntimeException("Datenbank-Support kann nicht erzeugt werden",
          e);
    }
  }

  public DBSupport getBestehendeDB() throws RemoteException
  {
    return Einstellungen.getDBService().getDriver();
  }

  public DBType getBestehendeDBType() throws RemoteException
  {
    DBSupport driver = getBestehendeDB();
    return DBType.getByClass(driver.getClass());
  }
}
