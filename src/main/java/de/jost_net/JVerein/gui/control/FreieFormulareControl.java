package de.jost_net.JVerein.gui.control;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import de.jost_net.JVerein.Queries.MitgliedQuery;
import de.jost_net.JVerein.Queries.MitgliedQuery.MitgliedAuswahl;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.io.FreiesFormularAusgabe;
import de.jost_net.JVerein.rmi.Formular;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Teilnehmer;
import de.jost_net.JVerein.rmi.Veranstaltung;
import de.jost_net.JVerein.keys.Ausgabeart;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.parts.Button;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class FreieFormulareControl extends DruckMailControl
{

  public FreieFormulareControl(AbstractView view)
  {
    super(view);
  }

  public Button getStartFreieFormulareButton(Object currentObject)
  {
    Button button = new Button("Starten", new Action()
    {
      @Override
      public void handleAction(Object context)
      {
        try
        {
          saveFilterSettings();
          new FreiesFormularAusgabe((Formular) FreieFormulareControl.this
              .getFormular(null).getValue()).aufbereiten(
                  getMitglieder(currentObject),
                  (Ausgabeart) getAusgabeart().getValue(), getBetreffString(),
                  getTxtString(), false, false, false);
        }
        catch (ApplicationException ae)
        {
          GUI.getStatusBar().setErrorText(ae.getMessage());
        }
        catch (Exception e)
        {
          Logger.error("Fehler bei der Freie Formulare Ausgabe.", e);
          GUI.getStatusBar().setErrorText(e.getMessage());
        }
      }
    }, null, true, "walking.png");
    return button;
  }

  private ArrayList<Mitglied> getMitglieder(Object object)
      throws RemoteException, ApplicationException
  {
    if (object instanceof Mitglied mitglied)
    {
      object = new Mitglied[] { mitglied };
    }
    if (object instanceof Mitglied[] mitglieder)
    {
      return new ArrayList<Mitglied>(Arrays.asList(mitglieder));
    }
    else if (object instanceof Veranstaltung veranstaltung)
    {
      return new ArrayList<Mitglied>(
          Arrays.asList(veranstaltung.getMitglieder()));
    }
    else if (object instanceof Veranstaltung[] veranstaltungen)
    {
      Map<Integer, Mitglied> mitgliederMap = new HashMap<>();
      for (Veranstaltung veranstaltung : veranstaltungen)
      {
        for (Mitglied m : veranstaltung.getMitglieder())
        {
          // Es könnte das gleiche Mitglied in mehreren Veranstaltungen geben
          if (!mitgliederMap.containsKey(Integer.valueOf(m.getID())))
          {
            mitgliederMap.put(Integer.valueOf(m.getID()), m);
          }
        }
      }
      return new ArrayList<Mitglied>(mitgliederMap.values());
    }
    else if (object instanceof Teilnehmer teilnehmer)
    {
      object = new Teilnehmer[] { teilnehmer };
    }
    if (object instanceof Teilnehmer[] teilnehmerArray)
    {
      ArrayList<Mitglied> list = new ArrayList<Mitglied>();
      for (Teilnehmer teilnehmer : teilnehmerArray)
      {
        list.add(teilnehmer.getMitglied());
      }
      return list;
    }
    ArrayList<Mitglied> mitglieder = new MitgliedQuery(this)
        .get(MitgliedAuswahl.ALLE, null);
    if (mitglieder.size() == 0)
    {
      throw new ApplicationException(
          "Für die gewählten Filterkriterien wurden keine Mitglieder gefunden.");
    }
    return mitglieder;
  }

  @Override
  DruckMailEmpfaenger getDruckMailMitglieder(Object object, String option)
      throws RemoteException, ApplicationException
  {
    ArrayList<Mitglied> mitglieder = getMitglieder(object);
    List<DruckMailEmpfaengerEntry> liste = new ArrayList<>();
    String text = null;
    int ohneMail = 0;

    for (Mitglied m : mitglieder)
    {
      String mail = m.getEmail();
      if ((mail == null || mail.isEmpty())
          && getAusgabeart().getValue() == Ausgabeart.MAIL)
      {
        ohneMail++;
      }
      liste.add(new DruckMailEmpfaengerEntry("Freies Formular", mail,
          m.getName(), m.getVorname(), m.getMitgliedstyp()));
    }

    if (ohneMail == 1)
    {
      text = ohneMail + " Mitglied hat keine Mail Adresse.";
    }
    else if (ohneMail > 1)
    {
      text = ohneMail + " Mitglieder haben keine Mail Adresse.";
    }
    return new DruckMailEmpfaenger(liste, text);
  }

  @Override
  public List<Mitglied> getEmpfaengerList()
      throws RemoteException, ApplicationException
  {
    return getMitglieder(this.view.getCurrentObject());
  }

  @Override
  public String getInfoText(Object selection) throws RemoteException
  {
    Mitglied[] mitglieder = null;
    String text = "";

    if (selection instanceof Mitglied)
    {
      mitglieder = new Mitglied[] { (Mitglied) selection };
    }
    else if (selection instanceof Mitglied[])
    {
      mitglieder = (Mitglied[]) selection;
    }
    else if (selection instanceof Veranstaltung veranstaltung)
    {
      mitglieder = veranstaltung.getMitglieder();
    }
    else if (selection instanceof Veranstaltung[] veranstaltungen)
    {
      Map<Integer, Mitglied> mitgliederMap = new HashMap<>();
      for (Veranstaltung veranstaltung : veranstaltungen)
      {
        for (Mitglied m : veranstaltung.getMitglieder())
        {
          // Es könnte das gleiche Mitglied in mehreren Veranstaltungen geben
          if (!mitgliederMap.containsKey(Integer.valueOf(m.getID())))
          {
            mitgliederMap.put(Integer.valueOf(m.getID()), m);
          }
        }
      }
      mitglieder = mitgliederMap.values().toArray(new Mitglied[0]);
    }
    else if (selection instanceof Teilnehmer teilnehmer)
    {
      mitglieder = new Mitglied[] { teilnehmer.getMitglied() };
    }
    else if (selection instanceof Teilnehmer[] teilnehmerArray)
    {
      ArrayList<Mitglied> list = new ArrayList<Mitglied>();
      for (Teilnehmer teilnehmer : teilnehmerArray)
      {
        list.add(teilnehmer.getMitglied());
      }
      mitglieder = list.toArray(new Mitglied[0]);
    }
    else
    {
      return "";
    }

    // Aufruf aus Mitglieder View
    if (mitglieder != null)
    {
      text = "Es wurden " + mitglieder.length + " Mitglieder ausgewählt";
      String fehlen = "";
      for (Mitglied m : mitglieder)
      {
        if (m.getEmail() == null || m.getEmail().isEmpty())
        {
          fehlen = fehlen + "\n - " + m.getName() + ", " + m.getVorname();
        }
      }
      if (fehlen.length() > 0)
      {
        text += "\nFolgende Mitglieder haben keine Mailadresse:" + fehlen;
      }
    }
    return text;
  }

  @Override
  protected void TabRefresh()
  {
    // Nichts tun, hier ist keine Tabelle implementiert
  }

  @Override
  public JVereinTablePart getTablePart() throws RemoteException
  {
    // Nichts tun, hier ist keine Tabelle implementiert
    return null;
  }

  @Override
  protected String getTableTitle()
  {
    // Nichts tun, hier ist keine Tabelle implementiert
    return null;
  }

  @Override
  protected String getTableSubtitle()
  {
    // Nichts tun, hier ist keine Tabelle implementiert
    return null;
  }

  @Override
  protected String getTableDateiname()
  {
    // Nichts tun, hier ist keine Tabelle implementiert
    return null;
  }
}
