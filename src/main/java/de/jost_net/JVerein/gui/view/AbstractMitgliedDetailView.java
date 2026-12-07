/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the 
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the 
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without 
 *  even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See 
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not, 
 * see <http://www.gnu.org/licenses/>.
 * 
 * heiner@jverein.de
 * www.jverein.de
 **********************************************************************/
package de.jost_net.JVerein.gui.view;

import java.rmi.RemoteException;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.TabFolder;
import org.eclipse.swt.widgets.TabItem;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.action.MitgliedDetailAction;
import de.jost_net.JVerein.gui.action.MitgliedDuplizierenAction;
import de.jost_net.JVerein.gui.action.MitgliedMailSendenAction;
import de.jost_net.JVerein.gui.action.NewAction;
import de.jost_net.JVerein.gui.action.NichtMitgliedDetailAction;
import de.jost_net.JVerein.gui.action.StartViewAction;
import de.jost_net.JVerein.gui.control.Savable;
import de.jost_net.JVerein.gui.control.LesefeldMitgliedControl;
import de.jost_net.JVerein.gui.control.MitgliedDetailControl;
import de.jost_net.JVerein.gui.control.MitgliedDetailControl.TabSelection;
import de.jost_net.JVerein.gui.control.MitgliedskontoControl;
import de.jost_net.JVerein.gui.dialogs.AbstractPartExportDialog.ExportArt;
import de.jost_net.JVerein.gui.parts.ButtonAreaRtoL;
import de.jost_net.JVerein.gui.parts.ButtonRtoL;
import de.jost_net.JVerein.gui.parts.HelpButton;
import de.jost_net.JVerein.gui.parts.SaveButton;
import de.jost_net.JVerein.gui.util.SimpleVerticalContainer;
import de.jost_net.JVerein.keys.Beitragsmodel;
import de.jost_net.JVerein.rmi.Lesefeld;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.server.MitgliedUtils;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.parts.Button;
import de.willuhn.jameica.gui.parts.ButtonArea;
import de.willuhn.jameica.gui.util.Color;
import de.willuhn.jameica.gui.util.Container;
import de.willuhn.jameica.gui.util.LabelGroup;
import de.willuhn.jameica.gui.util.ScrolledContainer;
import de.willuhn.jameica.gui.util.SimpleContainer;
import de.willuhn.jameica.gui.util.TabGroup;
import de.willuhn.jameica.messaging.StatusBarMessage;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public abstract class AbstractMitgliedDetailView extends AbstractDetailView
{
  private static final String ZUSATZBETRAEGE = "Zusatzbeträge";

  private static final String WIEDERVORLAGEN = "Wiedervorlagen";

  private static final String MAILS = "Mails";

  private static final String LEHRGAENGE = "Lehrgänge";

  private static final String VERANSTALTUNGEN = "Veranstaltungen";

  private static final String LESEFELDER = "Lesefelder";

  private static final String ARBEITSEINSAETZE = "Arbeitseinsätze";

  private static final String DOKUMENTE = "Dokumente";

  // Statische Variable, die den zuletzt ausgewählten Tab speichert.
  private static int tabindex = -1;

  // Die aufgerufene Funktion: B=Bearbeiten, N=Neu, D=Duplizieren
  int funktion = 'B';

  final MitgliedDetailControl control = new MitgliedDetailControl(this);

  final LesefeldMitgliedControl lesefeldControl = control.getLesefeldControl();

  final MitgliedskontoControl controlMk = new MitgliedskontoControl(this);

  private Container containerMitgliedschaft;

  private boolean sizeComputed = false;

  private Container containerStammdaten;

  private Container containerZahlung;

  private Container containerZusatzfelder;

  @Override
  public void bind() throws Exception
  {
    // Funktion ermitteln
    if (control.getMitgliedsnummer().getValue() == null)
    {
      if (control.getName(false).getValue() == null)
        funktion = 'N';
      else
        funktion = 'D';
    }

    zeichneUeberschrift(); // Einschub Ende

    ScrolledContainer scrolled = new ScrolledContainer(getParent(), 1);

    SimpleContainer oben = new SimpleContainer(scrolled.getComposite(), false,
        1);

    final TabFolder folder = new TabFolder(scrolled.getComposite(), SWT.NONE);

    scrolled.getComposite().addPaintListener(e -> {
      if (sizeComputed)
      {
        return;
      }
      sizeComputed = true;

      ScrolledComposite comp = ((ScrolledComposite) scrolled.getComposite()
          .getParent());
      comp.setExpandVertical(true);

      // Mindesthöhe
      int hoeheTab = 170;

      // Höchsten Tab berechnen
      // Alle anderen sind Listen, für die reicht die Mindeshöhe
      hoeheTab = Math.max(hoeheTab,
          getComputetTabHeight(containerMitgliedschaft));
      hoeheTab = Math.max(hoeheTab, getComputetTabHeight(containerStammdaten));
      hoeheTab = Math.max(hoeheTab, getComputetTabHeight(containerZahlung));
      hoeheTab = Math.max(hoeheTab,
          getComputetTabHeight(containerZusatzfelder));

      // Sollhöhe berechnen:
      // Höhe scrolled - Höhe Tab + berechente mindest Höhe Tab
      // +35 für Buttons, Tabkarten etc.
      comp.setMinHeight(
          scrolled.getComposite().computeSize(SWT.DEFAULT, SWT.DEFAULT).y
              - folder.computeSize(SWT.DEFAULT, SWT.DEFAULT).y + hoeheTab + 35);
    });

    folder.setLayoutData(new GridData(GridData.FILL_BOTH));
    folder.setBackground(Color.BACKGROUND.getSWTColor());

    DBIterator<Mitglied> zhl = Einstellungen.getDBService()
        .createList(Mitglied.class);
    MitgliedUtils.setNurAktive(zhl);
    MitgliedUtils.setMitglied(zhl);
    zhl.setOrder("ORDER BY name, vorname");

    int anzahlSpalten = Einstellungen.getSettingInt("AnzahlSpaltenStammdaten",
        2);
    boolean showInTab = Einstellungen.getSettingBoolean("ZeigeStammdatenInTab",
        false);
    zeicheStammdaten(showInTab ? folder : oben.getComposite(), anzahlSpalten);

    anzahlSpalten = Einstellungen.getSettingInt("AnzahlSpaltenMitgliedschaft",
        1);
    showInTab = Einstellungen.getSettingBoolean("ZeigeMitgliedschaftInTab",
        true);
    zeichneMitgliedschaft(showInTab ? folder : oben.getComposite(),
        anzahlSpalten);

    anzahlSpalten = Einstellungen.getSettingInt("AnzahlSpaltenZahlung", 1);
    showInTab = Einstellungen.getSettingBoolean("ZeigeZahlungInTab", true);
    zeichneZahlung(showInTab ? folder : oben.getComposite(), anzahlSpalten);

    showInTab = Einstellungen.getSettingBoolean("ZeigeZusatzbetraegeInTab",
        true);
    zeichneZusatzbeitraege(showInTab ? folder : oben.getComposite());

    showInTab = Einstellungen.getSettingBoolean("ZeigeMitgliedskontoInTab",
        true);
    zeichneMitgliedkonto(controlMk, showInTab ? folder : oben.getComposite());

    showInTab = Einstellungen.getSettingBoolean("ZeigeVermerkeInTab", true);
    zeichneVermerke(showInTab ? folder : oben.getComposite(), 1);

    showInTab = Einstellungen.getSettingBoolean("ZeigeWiedervorlageInTab",
        true);
    zeichneWiedervorlage(showInTab ? folder : oben.getComposite());

    showInTab = Einstellungen.getSettingBoolean("ZeigeMailsInTab", true);
    zeichneMails(showInTab ? folder : oben.getComposite());

    showInTab = Einstellungen.getSettingBoolean("ZeigeEigenschaftenInTab",
        true);
    zeichneEigenschaften(showInTab ? folder : oben.getComposite());

    anzahlSpalten = Einstellungen.getSettingInt("AnzahlSpaltenZusatzfelder", 1);
    showInTab = Einstellungen.getSettingBoolean("ZeigeZusatzfelderInTab", true);
    zeichneZusatzfelder(showInTab ? folder : oben.getComposite(),
        anzahlSpalten);

    showInTab = Einstellungen.getSettingBoolean("ZeigeLehrgaengeInTab", true);
    zeichneLehrgaenge(showInTab ? folder : oben.getComposite());

    showInTab = Einstellungen.getSettingBoolean("ZeigeVeranstaltungenInTab",
        true);
    zeichneVeranstaltungen(showInTab ? folder : oben.getComposite());

    showInTab = Einstellungen.getSettingBoolean("ZeigeFotoInTab", true);
    zeichneMitgliedfoto(showInTab ? folder : oben.getComposite());

    anzahlSpalten = Einstellungen.getSettingInt("AnzahlSpaltenLesefelder", 1);
    showInTab = Einstellungen.getSettingBoolean("ZeigeLesefelderInTab", true);
    zeichneLesefelder(showInTab ? folder : oben.getComposite());

    showInTab = Einstellungen.getSettingBoolean("ZeigeArbeitseinsatzInTab",
        true);
    zeichneArbeitseinsaetze(showInTab ? folder : oben.getComposite());

    showInTab = Einstellungen.getSettingBoolean("ZeigeDokumenteInTab", true);
    zeichneDokumente(showInTab ? folder : oben.getComposite());

    // Aktivier zuletzt ausgewählten Tab.
    if (tabindex != -1)
    {
      folder.setSelection(tabindex);
      checkLesefelder(folder);
      updateControl(folder);
    }
    folder.addSelectionListener(new SelectionListener()
    {

      // Wenn Tab angeklickt, speicher diesen um ihn später automatisch
      // wieder auszuwählen.
      @Override
      public void widgetSelected(SelectionEvent arg0)
      {
        tabindex = folder.getSelectionIndex();
        checkLesefelder(folder);
        updateControl(folder);
      }

      @Override
      public void widgetDefaultSelected(SelectionEvent arg0)
      {
        //
      }
    });

    zeichneButtonArea(getParent());

  }

  private void updateControl(TabFolder folder)
  {
    TabItem item = folder.getSelection()[0];
    switch (item.getText())
    {
      case ZUSATZBETRAEGE:
        control.setTabSelection(TabSelection.TAB_ZUSATZBETRAEGE);
        break;
      case WIEDERVORLAGEN:
        control.setTabSelection(TabSelection.TAB_WIEDERVORLAGEN);
        break;
      case MAILS:
        control.setTabSelection(TabSelection.TAB_MAILS);
        break;
      case LEHRGAENGE:
        control.setTabSelection(TabSelection.TAB_LEHRGAENGE);
        break;
      case VERANSTALTUNGEN:
        control.setTabSelection(TabSelection.TAB_VERANSTALTUNGEN);
        break;
      case LESEFELDER:
        control.setTabSelection(TabSelection.TAB_LESEFELDER);
        break;
      case ARBEITSEINSAETZE:
        control.setTabSelection(TabSelection.TAB_ARBEITSEINSAETZE);
        break;
      case DOKUMENTE:
        control.setTabSelection(TabSelection.TAB_DOKUMENTE);
        break;
      default:
        control.setTabSelection(TabSelection.NO_LIST_TAB);
    }
  }

  private int getComputetTabHeight(Container container)
  {
    if (container == null || !(container instanceof TabGroup))
    {
      return 0;
    }
    return container.getComposite().computeSize(SWT.DEFAULT, SWT.DEFAULT).y;
  }

  /**
   * Die Lesefelder werden nicht direkt beim Aufruf des MitgliedDetailView aus
   * der DB geladen, sondern erst wenn der Lesefelder Tab erstmalig angezeigt
   * wird. Wird der Tab selektiert, wird der Update im lesefeldControl
   * aufgerufen.
   * 
   * @param folder
   *          Der selektierte Folder unten im View
   */
  private void checkLesefelder(TabFolder folder)
  {
    // Index kann außerhalb dem Range liegen wenn Lesefelder selektiert waren
    // und dann auf Anzeige außerhalb der Tabs umgeschaltet wurde.
    if (tabindex < folder.getItemCount()
        && folder.getItem(tabindex).getText().equals(LESEFELDER))
    {
      try
      {
        lesefeldControl.updateLesefeldMitgliedList(control.getMitglied(),
            false);
      }
      catch (RemoteException e)
      {
        //
      }
    }
  }

  private void zeichneButtonArea(Composite parent)
      throws RemoteException, ApplicationException
  {
    ButtonAreaRtoL buttons = new ButtonAreaRtoL();
    buttons.addButton(new HelpButton(DokumentationUtil.MITGLIED));
    buttons.addButton(control.getZurueckButton());
    buttons.addButton(control.getInfoButton());
    buttons.addButton(control.getVorButton());
    if (!control.getMitglied().isNewObject())
    {
      buttons.addButton(new ButtonRtoL("Kontoauszug",
          new StartViewAction(KontoauszugMailView.class, true),
          control.getMitglied(), false, "document-print.png"));
    }

    buttons.addButton(new ButtonRtoL("Personalbogen",
        new StartViewAction(PersonalbogenMailView.class, true),
        control.getCurrentObject(), false, "document-print.png"));
    // R.M. 27.01.2013 Mitglieder sollten aus dem Dialog raus kopiert werden
    // können
    buttons.addButton(
        new ButtonRtoL("Duplizieren", new MitgliedDuplizierenAction(),
            control.getCurrentObject(), false, "edit-copy.png"));

    buttons.addButton("Mail", new MitgliedMailSendenAction(),
        getCurrentObject(), false, "envelope-open.png");
    buttons.addButton(new SaveButton(o -> {
      try
      {
        control.handleStore();
        GUI.getStatusBar().setSuccessText("Gespeichert");
        funktion = 'B';
        control.getMitgliedsnummer()
            .setValue(((Mitglied) getCurrentObject()).getID());
        zeichneUeberschrift();
        lesefeldControl.updateLesefeldMitgliedList(control.getMitglied(), true);
      }
      catch (RemoteException | ApplicationException e)
      {
        GUI.getStatusBar().setErrorText(e.getMessage());
      }
    }));

    buttons.addButton(new ButtonRtoL("Speichern und neu", context -> {
      try
      {
        control.handleStore();

        if (isMitgliedDetail())
        {
          new MitgliedDetailAction().handleAction(null);
        }
        else
        {
          new NichtMitgliedDetailAction().handleAction(null);
        }
        GUI.getStatusBar().setSuccessText("Gespeichert");
      }
      catch (ApplicationException e)
      {
        GUI.getStatusBar().setErrorText(e.getMessage());
      }
    }, null, false, "go-next.png", "CTRL+SHIFT+S")
    {
      @Override
      public void paint(Composite parent) throws RemoteException
      {
        if (((DBObject) getCurrentObject()).isNewObject())
        {
          super.paint(parent);
        }
      }
    });

    buttons.paint(parent);

    GUI.getView().addPanelButton(control.exportButton(ExportArt.PDF));
    GUI.getView().addPanelButton(control.exportButton(ExportArt.CSV));
    GUI.getView().addPanelButton(control.getDetailSpaltenPanelButton());
  }

  private void zeichneDokumente(Composite parentComposite)
      throws RemoteException
  {
    if ((Boolean) Einstellungen.getEinstellung(Property.DOKUMENTENSPEICHERUNG))
    {
      Container cont = getTabOrLabelContainer(parentComposite, DOKUMENTE);

      control.getBelegPart().paint(cont.getComposite());
    }
  }

  private void zeichneArbeitseinsaetze(Composite parentComposite)
      throws RemoteException
  {
    if (isMitgliedDetail()
        && (Boolean) Einstellungen.getEinstellung(Property.ARBEITSEINSATZ))
    {
      Container cont = getTabOrLabelContainer(parentComposite,
          ARBEITSEINSAETZE);

      ButtonArea buttonsarbeins = new ButtonArea();
      buttonsarbeins.addButton(control.getArbeitseinsatzNeu());
      buttonsarbeins.paint(cont.getComposite());

      cont.getComposite().setLayoutData(new GridData(GridData.FILL_VERTICAL));
      cont.getComposite().setLayout(new GridLayout(1, false));

      control.getArbeitseinsatzTable().paint(cont.getComposite());
    }
  }

  private void zeichneLesefelder(Composite parentComposite)
      throws RemoteException
  {
    if ((Boolean) Einstellungen.getEinstellung(Property.USELESEFELDER))
    {
      Container cont = getTabOrLabelContainer(parentComposite, LESEFELDER);

      cont.getComposite().setLayoutData(new GridData(GridData.FILL_VERTICAL));
      cont.getComposite().setLayout(new GridLayout(1, false));
      // Wenn Lesefelder nicht in der Tab Group angezeigt werden sondern oben,
      // dann gleich alle zeichen, sonst erst wenn der Tab selektiert wird
      if (cont instanceof LabelGroup)
      {
        lesefeldControl.initLesefeldMitgliedList(control.getMitglied());
      }
      ButtonArea buttonslesefelder = new ButtonArea();
      buttonslesefelder.addButton(new Button(
          "Neues Lesefeld", new NewAction(LesefeldDetailView.class,
              Lesefeld.class, control.getMitglied()),
          null, false, "document-new.png"));
      buttonslesefelder.paint(cont.getComposite());

      lesefeldControl.getLesefeldMitgliedList().paint(cont.getComposite());
    }
  }

  private void zeichneMitgliedfoto(Composite parentComposite)
      throws RemoteException
  {
    if (isMitgliedDetail()
        && (Boolean) Einstellungen.getEinstellung(Property.MITGLIEDFOTO))
    {
      Container cont = getTabOrLabelContainer(parentComposite, "Foto");
      cont.addLabelPair("Foto", control.getFoto());
    }
  }

  private void zeichneLehrgaenge(Composite parentComposite)
      throws RemoteException
  {
    if ((Boolean) Einstellungen.getEinstellung(Property.LEHRGAENGE))
    {
      Container cont = getTabOrLabelContainer(parentComposite, LEHRGAENGE);

      cont.getComposite().setLayoutData(new GridData(GridData.FILL_VERTICAL));
      cont.getComposite().setLayout(new GridLayout(1, false));

      ButtonArea buttonslehrg = new ButtonArea();
      buttonslehrg.addButton(control.getLehrgangNeu());
      buttonslehrg.paint(cont.getComposite());
      control.getLehrgaengeTable().paint(cont.getComposite());
    }
  }

  private void zeichneVeranstaltungen(Composite parentComposite)
      throws RemoteException
  {
    if ((Boolean) Einstellungen.getEinstellung(Property.VERANSTALTUNGEN))
    {
      Container cont = getTabOrLabelContainer(parentComposite, VERANSTALTUNGEN);

      cont.getComposite().setLayoutData(new GridData(GridData.FILL_VERTICAL));
      cont.getComposite().setLayout(new GridLayout(1, false));

      ButtonArea buttonsv = new ButtonArea();
      buttonsv.addButton(control.getVeranstaltungNeu());
      buttonsv.paint(cont.getComposite());
      control.getVeranstaltungTable().paint(cont.getComposite());
    }
  }

  private void zeichneZusatzfelder(Composite parentComposite, int spaltenanzahl)
      throws RemoteException
  {
    Input[] zusatzfelder = control.getZusatzfelder();
    if (zusatzfelder != null)
    {
      containerZusatzfelder = getTabOrLabelContainer(parentComposite,
          "Zusatzfelder");
      SimpleVerticalContainer svc = new SimpleVerticalContainer(
          containerZusatzfelder.getComposite(), true, spaltenanzahl);
      for (Input inp : zusatzfelder)
      {
        svc.addInput(inp);
      }
      svc.arrangeVertically();
    }
  }

  private void zeichneEigenschaften(Composite parentComposite)
      throws RemoteException
  {
    Container cont = getTabOrLabelContainer(parentComposite, "Eigenschaften");
    cont.getComposite().setLayout(new GridLayout(1, true));
    control.getEigenschaftenTree().paint(cont.getComposite());
  }

  private void zeichneWiedervorlage(Composite parentComposite)
      throws RemoteException
  {
    if ((Boolean) Einstellungen.getEinstellung(Property.WIEDERVORLAGE))
    {
      Container cont = getTabOrLabelContainer(parentComposite, WIEDERVORLAGEN);

      cont.getComposite().setLayoutData(new GridData(GridData.FILL_VERTICAL));
      cont.getComposite().setLayout(new GridLayout(1, false));

      ButtonArea buttonswvl = new ButtonArea();
      buttonswvl.addButton(control.getWiedervorlageNeu());
      buttonswvl.paint(cont.getComposite());
      control.getWiedervorlageTable().paint(cont.getComposite());
    }
  }

  private void zeichneMails(Composite parentComposite) throws RemoteException
  {
    if ((String) Einstellungen.getEinstellung(Property.SMTPSERVER) != null
        && ((String) Einstellungen.getEinstellung(Property.SMTPSERVER))
            .length() > 0)
    {
      Container cont = getTabOrLabelContainer(parentComposite, MAILS);

      control.getMailTable().paint(cont.getComposite());
    }
  }

  private void zeichneVermerke(Composite parentComposite, int spaltenanzahl)
      throws RemoteException
  {
    if ((Boolean) Einstellungen.getEinstellung(Property.VERMERKE))
    {
      Container cont = getTabOrLabelContainer(parentComposite, "Vermerke");
      SimpleContainer cols = new SimpleContainer(cont.getComposite(), true,
          spaltenanzahl * 2);

      // Stelle sicher, dass Eingabefeld sich über mehrere Zeilen erstreckt.
      GridData gridData = new GridData(GridData.FILL_BOTH);
      gridData.minimumHeight = 80;
      // wenn der Vermerk mehr Zeilen benötigt, sollte er die Scrollbar
      // einblenden.
      gridData.heightHint = 80;
      cols.getComposite().setLayoutData(gridData);

      cols.addLabelPair("Vermerk 1", control.getVermerk1());
      cols.addLabelPair("Vermerk 2", control.getVermerk2());
    }
  }

  /**
   * Zeichnet das Mitgliedskonto, wenn dieses aktiviert ist und es sich nicht um
   * ein neues Mitglied handelt (für dieses macht ein Mitgliedskonto noch kein
   * Sinn!)
   * 
   */
  private void zeichneMitgliedkonto(MitgliedskontoControl controlSollb,
      Composite parentComposite) throws RemoteException
  {
    if (!control.getMitglied().isNewObject())
    {
      Container cont = getTabOrLabelContainer(parentComposite, "Sollbuchungen");

      cont.getComposite().setLayoutData(new GridData(GridData.FILL_VERTICAL));
      cont.getComposite().setLayout(new GridLayout(1, false));

      ButtonArea buttonszus = new ButtonArea();
      buttonszus.addButton(control.getSollbuchungNeu());
      buttonszus.paint(cont.getComposite());
      controlSollb.getMitgliedskontoTree(control.getMitglied())
          .paint(cont.getComposite());
    }
  }

  private void zeichneZusatzbeitraege(Composite parentComposite)
      throws RemoteException
  {
    if ((Boolean) Einstellungen.getEinstellung(Property.ZUSATZBETRAG))
    {
      Container cont = getTabOrLabelContainer(parentComposite, ZUSATZBETRAEGE);

      cont.getComposite().setLayoutData(new GridData(GridData.FILL_VERTICAL));
      cont.getComposite().setLayout(new GridLayout(1, false));

      ButtonArea buttonszus = new ButtonArea();
      buttonszus.addButton(control.getZusatzbetragNeu());
      buttonszus.paint(cont.getComposite());
      control.getZusatzbetraegeTable().paint(cont.getComposite());
    }
  }

  private void zeichneZahlung(Composite parentComposite, int spaltenanzahl)
      throws RemoteException
  {
    containerZahlung = getTabOrLabelContainer(parentComposite, "Zahlung");
    GridLayout layout = new GridLayout(1, false);
    containerZahlung.getComposite().setLayout(layout);

    if ((Boolean) Einstellungen.getEinstellung(Property.ABWEICHENDEZAHLER))
    {
      LabelGroup abweichenderZahler = new LabelGroup(
          containerZahlung.getComposite(), "Abweichender Zahler");
      abweichenderZahler.getComposite().setLayout(new GridLayout(1, false));

      if ((Boolean) Einstellungen.getEinstellung(Property.ZUSATZADRESSEN))
      {
        ButtonArea buttons1 = new ButtonArea();
        buttons1.addButton(control.getAbweichenderZahlerErzeugenButton());
        buttons1.paint(abweichenderZahler.getComposite());
      }

      SimpleVerticalContainer cols1 = new SimpleVerticalContainer(
          abweichenderZahler.getComposite(), false, spaltenanzahl);
      cols1.addInput(control.getAbweichenderZahler());
      cols1.arrangeVertically();
    }
    LabelGroup zahlungsdaten = control
        .getZahlungsdatenLabelGroup(containerZahlung.getComposite());
    zahlungsdaten.getComposite().setLayout(new GridLayout(1, false));
    ButtonArea buttons2 = new ButtonArea();
    buttons2.addButton(control.getZahlungsdatenLoeschenButton());
    buttons2.paint(zahlungsdaten.getComposite());

    SimpleVerticalContainer cols2 = new SimpleVerticalContainer(
        zahlungsdaten.getComposite(), false, spaltenanzahl);
    cols2.addInput(control.getZahlungsweg());
    if (isMitgliedDetail())
    {
      switch (Beitragsmodel.getByKey(
          (Integer) Einstellungen.getEinstellung(Property.BEITRAGSMODEL)))
      {
        case GLEICHERTERMINFUERALLE:
          break;
        case MONATLICH12631:
          cols2.addInput(control.getZahlungsrhythmus());
          break;
        case FLEXIBEL:
          cols2.addInput(control.getZahlungstermin());
          break;
      }
    }
    cols2.addInput(control.getIban());
    cols2.addInput(control.getBic());
    cols2.addInput(control.getKontoinhaber());
    cols2.addInput(control.getMandatID());
    cols2.addInput(control.getMandatVersion());
    cols2.addInput(control.getMandatDatum());
    cols2.addInput(control.getLetzteLastschrift());
    cols2.arrangeVertically();

    if ((Boolean) Einstellungen.getEinstellung(Property.ABWEICHENDEZAHLER)
        && control.isZahltFuerVisible())
    {
      LabelGroup cont = new LabelGroup(containerZahlung.getComposite(),
          "Zahlt Beiträge und Zusatzbeträge für");
      control.getZahltFuer().paint(cont.getComposite());
    }
  }

  /**
   * Erzeugt einen Container, der in einem TabFolder oder einer LabelGroup
   * eingebettet ist. Ist parentComposite ein TabFolder wird SimpleContainer in
   * eine TabGroup eingebettet, anderenfalls in eine LabelGroup.
   * 
   * @param parentComposite
   *          Parent composite in das TabGroup bzw. LabelGroup und
   *          SimpleContainer gezeichnet wird.
   * @param titel
   *          Beschriftung von TabGroup bzw. LabelGroup
   * @return SimpleContainer, in den Inhalt gezeichnet werden kann.
   */
  private Container getTabOrLabelContainer(Composite parentComposite,
      String titel)
  {
    Container container;
    if (parentComposite instanceof TabFolder)
    {
      container = new TabGroup((TabFolder) parentComposite, titel);
    }
    else
    {
      container = new LabelGroup(parentComposite, titel);
    }
    return container;
  }

  private void zeichneMitgliedschaft(Composite parentComposite,
      int spaltenanzahl) throws RemoteException
  {
    if (isMitgliedDetail())
    {
      containerMitgliedschaft = getTabOrLabelContainer(parentComposite,
          "Mitgliedschaft");

      SimpleVerticalContainer cols = new SimpleVerticalContainer(
          containerMitgliedschaft.getComposite(), false, spaltenanzahl);

      if ((Boolean) Einstellungen
          .getEinstellung(Property.EXTERNEMITGLIEDSNUMMER))
      {
        cols.addInput(control.getExterneMitgliedsnummer());
      }
      else
      {
        cols.addInput(control.getMitgliedsnummer());
      }
      cols.addInput(control.getBeitragsgruppe(true));
      cols.addInput(control.getEintritt());
      cols.addInput(control.getAustritt());
      if ((Boolean) Einstellungen
          .getEinstellung(Property.INDIVIDUELLEBEITRAEGE))
      {
        cols.addInput(control.getIndividuellerBeitrag());
      }
      cols.addInput(control.getKuendigung());
      if ((Boolean) Einstellungen.getEinstellung(Property.STERBEDATUM)
          && control.getMitglied().getPersonenart().equalsIgnoreCase("n"))
      {
        cols.addInput(control.getSterbetag());
      }
      cols.arrangeVertically();
      if ((Boolean) Einstellungen
          .getEinstellung(Property.SEKUNDAEREBEITRAGSGRUPPEN))
      {
        containerMitgliedschaft
            .addPart(control.getMitgliedSekundaereBeitragsgruppeView());
      }

      if ((Boolean) Einstellungen
          .getEinstellung(Property.ZUKUENFTIGEBEITRAGSGRUPPEN))
      {
        containerMitgliedschaft.addPart(control.getZukuenftigeBeitraegeView());
      }

      if ((Boolean) Einstellungen.getEinstellung(Property.FAMILIENBEITRAG))
      {
        containerMitgliedschaft.addPart(control.getFamilienverband());
      }
    }
  }

  /**
   * Zeichnet GUI-Felder für Stammdaten. Wenn Kommunikationsdaten aktiviert
   * sind, werden drei Spalten angezeigt, ansonsten zwei.
   * 
   * @param parentComposite
   *          Composite auf dem gezeichnet wird.
   * @throws RemoteException
   */
  private void zeicheStammdaten(Composite parentComposite, int spaltenanzahl)
      throws RemoteException
  {
    containerStammdaten = getTabOrLabelContainer(parentComposite, "Stammdaten");
    SimpleVerticalContainer cols = new SimpleVerticalContainer(
        containerStammdaten.getComposite(), true, spaltenanzahl);

    if (!isMitgliedDetail())
    {
      cols.addInput(control.getMitgliedstyp());
    }
    cols.addInput(control.getAnrede());
    if (control.getMitglied().getPersonenart().equalsIgnoreCase("n"))
    {
      cols.addInput(control.getTitel());
    }
    if (control.getMitglied().getPersonenart().equalsIgnoreCase("j"))
    {
      control.getName(true).setName("Name Zeile 1");
      control.getVorname().setName("Name Zeile 2");
      control.getVorname().setMandatory(false);
    }
    cols.addInput(control.getName(true));
    cols.addInput(control.getVorname());
    cols.addInput(control.getAdressierungszusatz());

    cols.addInput(control.getStrasse());
    cols.addInput(control.getPlz());
    cols.addInput(control.getOrt());
    if ((Boolean) Einstellungen.getEinstellung(Property.AUSLANDSADRESSEN))
    {
      cols.addInput(control.getStaat());
    }
    if (control.getMitglied().getPersonenart().equalsIgnoreCase("n"))
    {
      cols.addInput(control.getGeburtsdatum());
      cols.addInput(control.getGeschlecht());
    }
    else
    {
      cols.addInput(control.getLeitwegID());
    }

    if ((Boolean) Einstellungen.getEinstellung(Property.KOMMUNIKATIONSDATEN))
    {
      cols.addInput(control.getTelefonprivat());
      cols.addInput(control.getHandy());
      cols.addInput(control.getTelefondienstlich());
      cols.addInput(control.getEmail());
    }
    cols.arrangeVertically();
  }

  /**
   * Zeichnet den Mitglieds-/Adressnamen in die Überschriftszeile
   */
  private void zeichneUeberschrift() throws RemoteException
  {
    String mgname = "";
    if (funktion == 'N')
      mgname = "- Neuanlage - ";
    if (funktion == 'D')
      mgname = "- Duplizieren - ";

    if (funktion == 'B' && isMitgliedDetail())
    {
      if ((Boolean) Einstellungen
          .getEinstellung(Property.EXTERNEMITGLIEDSNUMMER))
      {
        mgname = (String) control.getExterneMitgliedsnummer().getValue();
        if (mgname == null || mgname.isEmpty())
          mgname = "?";
        mgname = mgname + " - ";
      }
      else
        mgname = (String) control.getMitgliedsnummer().getValue() + " - ";
    }

    if (control.getName(false).getValue() != null)
      if (!((String) control.getName(false).getValue()).isEmpty())
      {
        mgname = mgname + (String) control.getName(false).getValue();
        if (!((String) control.getTitel().getValue()).isEmpty())
          mgname = mgname + ", " + (String) control.getTitel().getValue() + " "
              + (String) control.getVorname().getValue();
        else if (!((String) control.getVorname().getValue()).isEmpty())
          mgname = mgname + ", " + (String) control.getVorname().getValue();
      }
    GUI.getView().setTitle(getTitle() + " (" + mgname.trim() + ")");
  }

  public abstract String getTitle();

  public abstract boolean isMitgliedDetail();

  /**
   * Fuegt eine neue ButtonArea ohne Seperator hinzu.
   * 
   * @param buttonArea
   *          die hinzuzufuegende Button-Area.
   * @param composite
   *          in den gezeichnet werden soll Code ist aus
   *          de.willuhn.jameica.gui.util.Container kopiert
   */
  public void addButtonArea(ButtonArea buttonArea, Composite composite)
  {
    try
    {
      final GridData g = new GridData(
          GridData.FILL_HORIZONTAL | GridData.HORIZONTAL_ALIGN_END);
      g.horizontalSpan = 2;
      final Composite comp = new Composite(composite, SWT.NONE);
      comp.setLayoutData(g);

      final GridLayout gl = new GridLayout();
      gl.marginHeight = 0;
      gl.marginWidth = 0;
      comp.setLayout(gl);
      buttonArea.paint(comp);
    }
    catch (RemoteException e)
    {
      Logger.error("error while adding button area", e);
      Application.getMessagingFactory()
          .sendMessage(new StatusBarMessage(
              Application.getI18n().tr("Fehler beim Anzeigen des Buttons."),
              StatusBarMessage.TYPE_ERROR));
    }
  }

  @Override
  public void unbind() throws OperationCanceledException, ApplicationException
  {
    controlMk.deregisterMitgliedskontoConsumer();
    super.unbind();
  }

  @Override
  protected Savable getControl()
  {
    return control;
  }
}
