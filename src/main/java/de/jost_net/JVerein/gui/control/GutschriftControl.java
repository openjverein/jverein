package de.jost_net.JVerein.gui.control;

import java.io.File;
import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Shell;
import org.kapott.hbci.sepa.SepaVersion;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.Variable.AllgemeineMap;
import de.jost_net.JVerein.Variable.GutschriftMap;
import de.jost_net.JVerein.Variable.MitgliedMap;
import de.jost_net.JVerein.Variable.RechnungMap;
import de.jost_net.JVerein.gui.action.BugObjektEditAction;
import de.jost_net.JVerein.gui.action.InsertVariableDialogAction;
import de.jost_net.JVerein.gui.dialogs.AbrechnungVorschauDialog;
import de.jost_net.JVerein.gui.dialogs.GutschriftDialog;
import de.jost_net.JVerein.gui.dialogs.JVereinYesNoDialog;
import de.jost_net.JVerein.gui.input.BigDecimalInput;
import de.jost_net.JVerein.gui.input.BuchungsartInput;
import de.jost_net.JVerein.gui.input.BuchungsklasseInput;
import de.jost_net.JVerein.gui.input.SteuerInput;
import de.jost_net.JVerein.gui.menu.BugListMenu;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.io.AbrechnungSEPAParam;
import de.jost_net.JVerein.io.Gutschrift;
import de.jost_net.JVerein.io.GutschriftChecks;
import de.jost_net.JVerein.gui.input.BuchungsartInput.buchungsarttyp;
import de.jost_net.JVerein.keys.Abrechnungsausgabe;
import de.jost_net.JVerein.keys.ArtBuchungsart;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.Buchungsklasse;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Steuer;
import de.jost_net.JVerein.server.Bug;
import de.jost_net.JVerein.server.IGutschriftProvider;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.datasource.rmi.ObjectNotFoundException;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.input.AbstractInput;
import de.willuhn.jameica.gui.input.CheckboxInput;
import de.willuhn.jameica.gui.input.SelectInput;
import de.willuhn.jameica.gui.input.TextInput;
import de.willuhn.jameica.gui.parts.Button;
import de.willuhn.jameica.gui.util.Color;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.BackgroundTask;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class GutschriftControl extends AbstractAbrechnungControl
{

  private boolean isMitglied;

  private IGutschriftProvider[] providerArray;

  private TextInput zweckInput;

  private CheckboxInput fixerBetragAbrechnenInput;

  private BigDecimalInput fixerBetragInput;

  private AbstractInput buchungsartInput;

  private SelectInput buchungsklasseInput;

  private SelectInput steuerInput;

  public GutschriftControl(IGutschriftProvider[] providerArray)
      throws RemoteException
  {
    this.isMitglied = providerArray[0] instanceof Mitglied;
    this.providerArray = providerArray;
  }

  public IGutschriftProvider[] getProviderArray()
  {
    return providerArray;
  }

  // Verwendungszweck
  public TextInput getZweckInput()
  {
    if (zweckInput != null)
    {
      return zweckInput;
    }
    zweckInput = new TextInput(settings.getString("verwendungszweck", ""));
    zweckInput.setMandatory(true);
    return zweckInput;
  }

  // Fixen Betrag erstatten
  public CheckboxInput getFixerBetragAbrechnenInput()
  {
    if (fixerBetragAbrechnenInput != null)
    {
      return fixerBetragAbrechnenInput;
    }
    if (isMitglied)
    {
      fixerBetragAbrechnenInput = new CheckboxInput(true);
    }
    else
    {
      fixerBetragAbrechnenInput = new CheckboxInput(
          settings.getBoolean("fixerBetragAbrechnen", false));
      fixerBetragAbrechnenInput.addListener(e -> {
        updateFixerBetragInput();
        updateBuchungsartInput();
        updateBuchungsklasseInput();
        updateSteuerInput();
      });
    }
    fixerBetragAbrechnenInput
        .setName(" *Sonst ganzen Betrag erstatten und Fehlbeträge verrechnen.");
    return fixerBetragAbrechnenInput;
  }

  // Erstattungsbetrag
  public BigDecimalInput getFixerBetragInput()
  {
    if (fixerBetragInput != null)
    {
      return fixerBetragInput;
    }
    String tmp = settings.getString("fixerBetrag", "");
    if (tmp != null && !tmp.isEmpty())
    {
      fixerBetragInput = new BigDecimalInput(new BigDecimal((tmp)),
          Einstellungen.BIGDECIMALFORMAT);
    }
    else
    {
      fixerBetragInput = new BigDecimalInput(Einstellungen.BIGDECIMALFORMAT);
    }
    updateFixerBetragInput();
    return fixerBetragInput;
  }

  public AbstractInput getBuchungsartInput() throws RemoteException
  {
    if (buchungsartInput != null)
    {
      return buchungsartInput;
    }
    Buchungsart ba = null;
    String buchungsart = settings.getString("buchungsart", "");
    if (buchungsart.length() > 0)
    {
      try
      {
        ba = (Buchungsart) Einstellungen.getDBService()
            .createObject(Buchungsart.class, buchungsart);
      }
      catch (ObjectNotFoundException e)
      {
        // Dann erste aus der Liste
      }
    }
    buchungsartInput = new BuchungsartInput().getBuchungsartInput(ba,
        buchungsarttyp.BUCHUNGSART, (Integer) Einstellungen
            .getEinstellung(Property.BUCHUNGBUCHUNGSARTAUSWAHL));
    buchungsartInput.addListener(e -> {
      try
      {
        if (buchungsklasseInput != null && buchungsartInput.getValue() != null)
        {
          buchungsklasseInput.setValue(
              ((Buchungsart) buchungsartInput.getValue()).getBuchungsklasse());
        }
        if (steuerInput != null && buchungsartInput.getValue() != null)
        {
          steuerInput.setValue(
              ((Buchungsart) buchungsartInput.getValue()).getSteuer());
        }
      }
      catch (RemoteException e1)
      {
        Logger.error("Fehler", e1);
      }
    });
    updateBuchungsartInput();
    return buchungsartInput;
  }

  public SelectInput getBuchungsklasseInput() throws RemoteException
  {
    if (buchungsklasseInput != null)
    {
      return buchungsklasseInput;
    }
    Buchungsklasse bk = null;
    String buchungskl = settings.getString("buchungsklasse", "");
    if (buchungskl.length() > 0)
    {
      try
      {
        bk = (Buchungsklasse) Einstellungen.getDBService()
            .createObject(Buchungsklasse.class, buchungskl);
      }
      catch (ObjectNotFoundException e)
      {
        // Dann erste aus der Liste
      }
    }
    buchungsklasseInput = new BuchungsklasseInput()
        .getBuchungsklasseInput(buchungsklasseInput, bk);
    updateBuchungsklasseInput();
    return buchungsklasseInput;
  }

  public boolean isBuchungsklasseInputActiv()
  {
    return buchungsklasseInput != null;
  }

  public SelectInput getSteuerInput() throws RemoteException
  {
    if (steuerInput != null)
    {
      return steuerInput;
    }
    Steuer st = null;
    String steuer = settings.getString("steuer", "");
    if (steuer.length() > 0)
    {
      try
      {
        st = (Steuer) Einstellungen.getDBService().createObject(Steuer.class,
            steuer);
      }
      catch (ObjectNotFoundException e)
      {
        // Dann erste aus der Liste
      }
    }
    steuerInput = new SteuerInput(st);
    steuerInput.setPleaseChoose("Keine Steuer");
    updateSteuerInput();
    return steuerInput;
  }

  public boolean isSteuerInputActiv()
  {
    return steuerInput != null;
  }

  private void updateFixerBetragInput()
  {
    fixerBetragInput
        .setMandatory((boolean) fixerBetragAbrechnenInput.getValue());
    fixerBetragInput.setEnabled((boolean) fixerBetragAbrechnenInput.getValue());
  }

  private void updateBuchungsartInput()
  {
    // Die Reihenfolge von mandatory und enabled ist abhängig von
    // enable/disable. Sonst klappt das mit der gelben Farbe nicht
    if ((boolean) fixerBetragAbrechnenInput.getValue())
    {
      buchungsartInput.setEnabled(true);
      buchungsartInput.setMandatory(true);
    }
    else
    {
      buchungsartInput.setMandatory(false);
      buchungsartInput.setEnabled(false);
    }
  }

  private void updateBuchungsklasseInput()
  {
    if (buchungsklasseInput != null)
    {
      // Die Reihenfolge von mandatory und enabled ist abhängig von
      // enable/disable. Sonst klappt das mit der gelben Farbe nicht
      if ((boolean) fixerBetragAbrechnenInput.getValue())
      {
        buchungsklasseInput.setEnabled(true);
        buchungsklasseInput.setMandatory(true);
      }
      else
      {
        buchungsklasseInput.setMandatory(false);
        buchungsklasseInput.setEnabled(false);
      }
    }
  }

  private void updateSteuerInput()
  {
    if (steuerInput != null)
    {
      steuerInput.setEnabled((boolean) fixerBetragAbrechnenInput.getValue());
    }
  }

  public Button getVZweckVariablenButton() throws RemoteException
  {
    Map<String, Object> map = GutschriftMap.getDummyMap(null);
    map = new AllgemeineMap().getMap(map);
    map = MitgliedMap.getDummyMap(map);
    Button b = new Button("Verwendungszweck Variablen",
        new InsertVariableDialogAction(map), null, false, "bookmark.png");
    return b;
  }

  public Button getRZweckVariablenButton() throws RemoteException
  {
    Map<String, Object> rmap = new AllgemeineMap().getMap(null);
    rmap = GutschriftMap.getDummyMap(rmap);
    rmap = MitgliedMap.getDummyMap(rmap);
    rmap = RechnungMap.getDummyMap(rmap);
    Button b = new Button("Rechnungstext Variablen",
        new InsertVariableDialogAction(rmap), null, false, "bookmark.png");
    return b;
  }

  public Button getErstellenButton(GutschriftDialog dialog)
  {
    Button b = new Button("Erstellen", context -> {
      try
      {
        status.setValue("");
        String error = checkInput();
        if (error != null)
        {
          bugsList.removeAll();
          bugsList.addItem(new Bug(null, error, Bug.ERROR));
          status.setValue("Es existieren Warnungen/Fehler, bitte beheben!");
          status.setColor(Color.ERROR);
          return;
        }
        refreshBugsList();

        // Prüfen ob Error oder Warning vorliegen. Bei Error nicht weiter
        // machen.
        @SuppressWarnings("unchecked")
        List<Bug> bugs = bugsList.getItems();
        for (Bug bug : bugs)
        {
          if (bug.getKlassifikation() == Bug.ERROR)
          {
            status.setValue("Es existieren Fehler, bitte beheben!");
            status.setColor(Color.ERROR);
            return;
          }
        }

        boolean warning = false;
        for (Bug bug : bugs)
        {
          if (bug.getKlassifikation() == Bug.WARNING)
          {
            warning = true;
            break;
          }
        }
        if (warning)
        {
          JVereinYesNoDialog d = new JVereinYesNoDialog(
              JVereinYesNoDialog.POSITION_CENTER);
          d.setTitle("Warnungen");
          d.setText(
              "Es existieren Warnungen.\nWenn fortgefahren wird, werden betroffene Einträge übersprungen.\nFortfahren?");
          Boolean choice = (Boolean) d.open();
          if (!choice.booleanValue())
          {
            return;
          }
        }
        saveSettings();
        startAbrechnung();
        dialog.close();
      }
      catch (ApplicationException e)
      {
        GUI.getStatusBar().setErrorText(e.getMessage());
      }
      catch (Exception e)
      {
        GUI.getStatusBar().setErrorText(e.getMessage());
        Logger.error("Fehler", e);
      }
    }, null, true, "ok.png");
    return b;
  }

  protected void startAbrechnung() throws ApplicationException, RemoteException
  {
    final AbrechnungSEPAParam param = getAbrechnungSEPAParam();

    BackgroundTask t = new BackgroundTask()
    {
      private boolean interrupt = false;

      @Override
      public void run(ProgressMonitor monitor) throws ApplicationException
      {
        try
        {
          Gutschrift abrechnung = new Gutschrift();
          abrechnung.abrechnen(param, getProviderArray(), monitor, this,
              abrl -> {
                if (!new AbrechnungVorschauDialog(abrl).open())
                {
                  throw new OperationCanceledException();
                }

                GUI.getDisplay().syncExec(() -> {
                  if (param.abbuchungsausgabe == Abrechnungsausgabe.SEPA_DATEI)
                  {
                    Shell shell = GUI.getDisplay().getActiveShell();
                    FileDialog fd = new FileDialog(
                        shell == null ? GUI.getShell() : shell, SWT.SAVE);
                    fd.setText("SEPA-Ausgabedatei wählen.");
                    String path = settings.getString("lastdir.sepa",
                        System.getProperty("user.home"));
                    if (path != null && path.length() > 0)
                    {
                      fd.setFilterPath(path);
                    }
                    fd.setFileName(
                        VorlageUtil.getName(VorlageTyp.GUTSCHRIFT_DATEINAME)
                            + ".xml");
                    fd.setFilterExtensions(new String[] { "*.xml" });

                    String file = fd.open();
                    if (file == null || file.length() == 0)
                    {
                      GUI.getStatusBar()
                          .setErrorText("Keine Datei ausgewählt!");
                      return;
                    }
                    if (!file.toLowerCase().endsWith(".xml"))
                    {
                      file = file + ".xml";
                    }
                    param.sepafileRCUR = new File(file);
                    // Wir merken uns noch das Verzeichnis fürs nächste mal
                    settings.setAttribute("lastdir.sepa",
                        param.sepafileRCUR.getParent());
                  }
                });
              });

          monitor.setPercentComplete(100);
          monitor.setStatus(ProgressMonitor.STATUS_DONE);
          GUI.getStatusBar()
              .setSuccessText("Abrechnung durchgeführt" + param.getText());
        }
        catch (ApplicationException ae)
        {
          GUI.getStatusBar().setErrorText(ae.getMessage());
          throw ae;
        }
      }

      @Override
      public void interrupt()
      {
        interrupt = true;
      }

      @Override
      public boolean isInterrupted()
      {
        return interrupt;
      }
    };
    Application.getController().start(t);
  }

  @Override
  protected void saveSettings()
  {
    super.saveSettings();
    try
    {
      settings.setAttribute("verwendungszweck", (String) zweckInput.getValue());

      if (!isMitglied)
      {
        // Fixen Betrag erstatten
        settings.setAttribute("fixerBetragAbrechnen",
            (boolean) fixerBetragAbrechnenInput.getValue());
      }

      if ((BigDecimal) fixerBetragInput.getValue() != null)
      {
        settings.setAttribute("fixerBetrag",
            ((BigDecimal) fixerBetragInput.getValue()).toString());
      }
      else
      {
        settings.setAttribute("fixerBetrag", "");
      }

      if ((Buchungsart) buchungsartInput.getValue() != null)
      {
        settings.setAttribute("buchungsart",
            ((Buchungsart) buchungsartInput.getValue()).getID());
      }
      else
      {
        settings.setAttribute("buchungsart", "");
      }
      if (buchungsklasseInput != null)
      {
        if ((Buchungsklasse) buchungsklasseInput.getValue() != null)
        {
          settings.setAttribute("buchungsklasse",
              ((Buchungsklasse) buchungsklasseInput.getValue()).getID());
        }
        else
        {
          settings.setAttribute("buchungsklasse", "");
        }
      }
      if (steuerInput != null)
      {
        if ((Steuer) steuerInput.getValue() != null)
        {
          settings.setAttribute("steuer",
              ((Steuer) steuerInput.getValue()).getID());
        }
        else
        {
          settings.setAttribute("steuer", "");
        }
      }
    }
    catch (RemoteException ex)
    {
      Logger.error("Fehler beim Speichern der Eingaben", ex);
    }
  }

  @Override
  protected String checkInput()
  {
    try
    {
      if (getZweckInput().getValue() == null
          || ((String) getZweckInput().getValue()).isEmpty())
      {
        return ("Bitte Verwendungszweck eingeben");
      }
      if (getFaelligkeit().getValue() == null)
      {
        return ("Bitte Ausführungsdatum auswählen");
      }
      if ((Boolean) Einstellungen.getEinstellung(Property.RECHNUNGENANZEIGEN)
          && (boolean) getRechnung().getValue())
      {
        if (getRechnungsformular().getValue() == null)
        {
          return ("Bitte Erstattungsformular auswählen");
        }
        if (getRechnungsdatum().getValue() == null)
        {
          return ("Bitte Rechnungsdatum auswählen");
        }
      }
      if ((boolean) getFixerBetragAbrechnenInput().getValue())
      {
        if (getFixerBetragInput().getValue() == null
            || ((BigDecimal) getFixerBetragInput().getValue()).signum() <= 0)
        {
          return ("Bitte positiven Erstattungsbetrag eingeben");
        }
        if (getBuchungsartInput().getValue() == null)
        {
          return ("Bitte Buchungsart eingeben");
        }
        if (buchungsklasseInput != null
            && getBuchungsklasseInput().getValue() == null)
        {
          return ("Bitte Buchungsklasse eingeben");
        }
        if (steuerInput != null)
        {
          Buchungsart buchungsart = (Buchungsart) getBuchungsartInput()
              .getValue();
          Steuer steuer = (Steuer) getSteuerInput().getValue();
          if (steuer != null && buchungsart != null)
          {
            if (buchungsart.getSpende() || buchungsart.getAbschreibung())
            {
              return ("Bei Spenden und Abschreibungen ist keine Steuer möglich.");
            }
            if (steuer.getBuchungsart().getArt() != buchungsart.getArt())
            {
              switch (buchungsart.getArt())
              {
                case ArtBuchungsart.AUSGABE:
                  return ("Umsatzsteuer statt Vorsteuer gewählt!");
                case ArtBuchungsart.EINNAHME:
                  return ("Vorsteuer statt Umsatzsteuer gewählt!");
                // Umbuchung ist bei Anlagebuchungen möglich,
                // Hier ist eine Vorsteuer (Kauf) und Umsatzsteuer (Verkauf)
                // möglich
                case ArtBuchungsart.UMBUCHUNG:
                  break;
              }
            }
          }
        }
      }
    }
    catch (RemoteException re)
    {
      return ("Fehler beim Auswerten der Eingabe!");
    }
    return null;
  }

  @Override
  public JVereinTablePart getBugsList()
  {
    if (bugsList != null)
    {
      return bugsList;
    }
    bugsList = new JVereinTablePart(getInitialBugs(),
        new BugObjektEditAction());
    bugsList.addColumn("Typ", "objektName");
    bugsList.addColumn("ID", "objektId");
    bugsList.addColumn("Zahler", "zahlerName");
    bugsList.addColumn("Meldung", "meldung");
    bugsList.addColumn("Klassifikation", "klassifikationText");
    bugsList.setContextMenu(new BugListMenu());
    return bugsList;
  }

  @Override
  protected List<Bug> getBugs()
  {
    ArrayList<Bug> bugs = new ArrayList<>();
    try
    {
      checkVerrechnungskonto(bugs);
      checkGlobal(bugs);
      AbrechnungSEPAParam params = new AbrechnungSEPAParam(this, null);
      for (IGutschriftProvider provider : getProviderArray())
      {
        GutschriftChecks.doChecks(params, provider, bugs);
      }

      if (bugs.isEmpty())
      {
        bugs.add(new Bug(null, KEINFEHLER, Bug.HINT));
      }
    }
    catch (Exception ex)
    {
      bugs.add(new Bug(null, ex.getMessage(), Bug.ERROR));
    }

    return bugs;
  }

  @Override
  protected AbrechnungSEPAParam getSEPAParam(SepaVersion sepaVersion)
      throws RemoteException, ApplicationException
  {
    return new AbrechnungSEPAParam(this, sepaVersion);
  }
}
