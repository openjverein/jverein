Warning: truncated output (original token count: 26661)
Total output lines: 3409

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
package de.jost_net.JVerein.gui.control;

import java.io.IOException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.Date;
import java.util.List;
import java.util.TreeSet;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import org.kapott.hbci.sepa.SepaVersion;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.DBTools.DBTransaction;
import de.jost_net.JVerein.Messaging.MarkOverdueMessageConsumer;
import de.jost_net.JVerein.gui.formatter.IBANFormatter;
import de.jost_net.JVerein.gui.input.BICInput;
import de.jost_net.JVerein.gui.input.BigDecimalInput;
import de.jost_net.JVerein.gui.input.EmailInput;
import de.jost_net.JVerein.gui.input.FormularInput;
import de.jost_net.JVerein.gui.input.IBANInput;
import de.jost_net.JVerein.gui.input.KontoauswahlInput;
import de.jost_net.JVerein.gui.input.SEPALandInput;
import de.jost_net.JVerein.gui.input.SEPALandObject;
import de.jost_net.JVerein.gui.input.StaatSearchInput;
import de.jost_net.JVerein.gui.navigation.JVereinNavigationItem;
import de.jost_net.JVerein.io.MailSender;
import de.jost_net.JVerein.io.MailSender.IMAPCopyData;
import de.jost_net.JVerein.keys.AbstractInputAuswahl;
import de.jost_net.JVerein.keys.AfaOrt;
import de.jost_net.JVerein.keys.Altermodel;
import de.jost_net.JVerein.keys.ArbeitsstundenModel;
import de.jost_net.JVerein.keys.Beitragsmodel;
import de.jost_net.JVerein.keys.BuchungsartAnzeige;
import de.jost_net.JVerein.keys.BuchungsartSort;
import de.jost_net.JVerein.keys.FormularArt;
import de.jost_net.JVerein.keys.JahresvergleichHorizont;
import de.jost_net.JVerein.keys.SepaMandatIdSource;
import de.jost_net.JVerein.keys.Staat;
import de.jost_net.JVerein.keys.Zahlungsrhythmus;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Formular;
import de.jost_net.JVerein.rmi.Konto;
import de.jost_net.JVerein.rmi.MailAnhang;
import de.jost_net.JVerein.server.ExtendedDBIterator;
import de.jost_net.JVerein.server.PseudoDBObject;
import de.jost_net.JVerein.util.SteuerUtil;
import de.jost_net.OBanToo.SEPA.Land.SEPALaender;
import de.jost_net.OBanToo.SEPA.Land.SEPALand;
import de.willuhn.jameica.gui.AbstractControl;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.Navigation;
import de.willuhn.jameica.gui.NavigationItem;
import de.willuhn.jameica.gui.dialogs.SimpleDialog;
import de.willuhn.jameica.gui.dialogs.YesNoDialog;
import de.willuhn.jameica.gui.extension.ExtensionRegistry;
import de.willuhn.jameica.gui.input.CheckboxInput;
import de.willuhn.jameica.gui.input.DateInput;
import de.willuhn.jameica.gui.input.DialogInput;
import de.willuhn.jameica.gui.input.DirectoryInput;
import de.willuhn.jameica.gui.input.ImageInput;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.IntegerInput;
import de.willuhn.jameica.gui.input.PasswordInput;
import de.willuhn.jameica.gui.input.ScaleInput;
import de.willuhn.jameica.gui.input.SelectInput;
import de.willuhn.jameica.gui.input.TextAreaInput;
import de.willuhn.jameica.gui.input.TextInput;
import de.willuhn.jameica.hbci.HBCIProperties;
import de.willuhn.jameica.messaging.QueryMessage;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.jameica.system.Settings;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.Base64;

public class EinstellungControl extends AbstractControl
{
  private Input name;

  private Input strasse;

  private Input plz;

  private Input ort;

  private TextInput finanzamt;

  private TextInput steuernummer;

  private DateInput bescheiddatum;

  private CheckboxInput vorlaeufig;

  private DateInput veranlagungvon;

  private DateInput veranlagungbis;

  private TextInput beguenstigterzweck;

  private CheckboxInput mitgliedsbetraege;

  private TextInput bic;

  private IBANInput iban;

  private TextInput glaeubigerid;

  private CheckboxInput geburtsdatumpflicht;

  private CheckboxInput nichtmitgliedgeburtsdatumpflicht;

  private CheckboxInput nichtmitgliedpflichteigenschaften;

  private CheckboxInput jmitgliedpflichteigenschaften;

  private CheckboxInput jnichtmitgliedpflichteigenschaften;

  private CheckboxInput eintrittsdatumpflicht;

  private CheckboxInput sterbedatum;

  private CheckboxInput kommunikationsdaten;

  private CheckboxInput sekundaerebeitragsgruppen;

  private CheckboxInput zukuenftigebeitragsgruppen;

  private CheckboxInput zusatzbetrag;

  private CheckboxInput vermerke;

  private CheckboxInput wiedervorlage;

  private CheckboxInput lehrgaenge;

  private CheckboxInput juristischepersonen;

  private CheckboxInput mitgliedfoto;

  private CheckboxInput uselesefelder;

  private CheckboxInput usezusatzfelder;

  private CheckboxInput zusatzadressen;

  private CheckboxInput auslandsadressen;

  private CheckboxInput arbeitseinsatz;

  private CheckboxInput dokumentenspeicherung;

  private CheckboxInput individuellebeitraege;

  private TextInput rechnungtextabbuchung;

  private TextInput rechnungtextueberweisung;

  private TextInput rechnungtextbar;

  private TextInput rechnungtextgutschrift;

  private IntegerInput zaehlerlaenge;

  private CheckboxInput externemitgliedsnummer;

  private SelectInput arbeitsstundenmodel;

  private SelectInput beitragsmodel;

  private SelectInput sepamandatidsourcemodel;

  private BigDecimalInput spendenbescheinigungminbetrag;

  private CheckboxInput spendenbescheinigungprintbuchungsart;

  private TextInput beginngeschaeftsjahr;

  private CheckboxInput autobuchunguebernahme;

  private CheckboxInput unterdrueckungohnebuchung;

  private CheckboxInput kontonummer_in_buchungsliste;

  private IntegerInput unterdrueckunglaenge;

  private IntegerInput unterdrueckungkonten;

  private CheckboxInput automatische_buchungskorrektur_hibiscus;

  private TextInput smtp_server;

  private IntegerInput smtp_port;

  private TextInput smtp_auth_user;

  private PasswordInput smtp_auth_pwd;

  private EmailInput smtp_from_address;

  private TextInput smtp_from_anzeigename;

  private CheckboxInput smtp_ssl;

  private CheckboxInput smtp_starttls;

  private ScaleInput mailverzoegerung;

  private TextInput alwaysBccTo;

  private TextInput alwaysCcTo;

  private CheckboxInput copyToImapFolder;

  private TextInput imapAuthUser;

  private PasswordInput imapAuthPwd;

  private TextInput imapHost;

  private IntegerInput imapPort;

  private CheckboxInput imap_ssl;

  private CheckboxInput imap_starttls;

  private TextInput imapSentFolder;

  private TextAreaInput mailsignatur;

  private SelectInput zahlungsweg;

  private SelectInput nmzahlungsweg;

  private SelectInput zahlungsrhytmus;

  private SelectInput sepaland;

  private SelectInput sepaversion;

  private SelectInput ct1sepaversion;

  private Input altersgruppen;

  private Input jubilaeen;

  private Input altersjubilaeen;

  private IntegerInput jubilarStartAlter;

  private Settings settings;

  private IntegerInput AnzahlSpaltenStammdatenInput;

  private IntegerInput AnzahlSpaltenZusatzfelderInput;

  private IntegerInput AnzahlSpaltenMitgliedschaftInput;

  private IntegerInput AnzahlSpaltenZahlungInput;

  private CheckboxInput ZeigeStammdatenInTabInput;

  private CheckboxInput ZeigeMitgliedschaftInTabInput;

  private CheckboxInput ZeigeZahlungInTabInput;

  private CheckboxInput ZeigeZusatzbeitraegeInTabInput;

  private CheckboxInput ZeigeMitgliedskontoInTabInput;

  private CheckboxInput ZeigeVermerkeInTabInput;

  private CheckboxInput ZeigeWiedervorlageInTabInput;

  private CheckboxInput ZeigeMailsInTabInput;

  private CheckboxInput ZeigeEigenschaftenInTabInput;

  private CheckboxInput ZeigeZusatzfelderInTabInput;

  private CheckboxInput ZeigeLehrgaengeInTabInput;

  private CheckboxInput ZeigeFotoInTabInput;

  private CheckboxInput ZeigeLesefelderInTabInput;

  private CheckboxInput ZeigeArbeitseinsatzInTabInput;

  private CheckboxInput ZeigeDokumenteInTabInput;

  private CheckboxInput zusatzbetragAusgetretene;

  private CheckboxInput keineistbuchungbeilastschrift;

  private CheckboxInput zahlerbeilastschrift;

  private SelectInput altersmodel;

  private ScaleInput sepadatumoffset;

  private SelectInput buchungBuchungsartAuswahl;

  private SelectInput mitgliedAuswahl;

  private SelectInput buchungsartsort;

  private SelectInput buchungsartanzeige;

  private CheckboxInput abrlabschliessen;

  private CheckboxInput optiert;

  private CheckboxInput optiertpflicht;

  private CheckboxInput unterschriftdrucken;

  private ImageInput unterschrift;

  private CheckboxInput anhangspeichern;

  private CheckboxInput freiebuchungsklasse;

  private CheckboxInput wirtschaftsplanung;

  private CheckboxInput summenAnlagenkonto;

  private CheckboxInput leerespalte;

  private SelectInput jahresvergleichHorizont;

  private IntegerInput qrcodesize;

  private TextInput qrcodetext;

  private TextInput qrcodeinfom;
…21661 tokens truncated…xtbar.getValue());
      Integer length = (Integer) zaehlerlaenge.getValue();
      Einstellungen.setEinstellung(Property.ZAEHLERLAENGE, length);
      Einstellungen.setEinstellung(Property.QRCODESIZEINMM,
          (Integer) qrcodesize.getValue());
      Einstellungen.setEinstellung(Property.QRCODETEXTVELOCITY,
          (String) qrcodetext.getValue());
      Einstellungen.setEinstellung(Property.QRCODEINTRO,
          (String) qrcodeintro.getValue());

      DBTransaction.commit();

      GUI.getStatusBar().setSuccessText("Einstellungen gespeichert");
    }
    catch (RemoteException | ApplicationException e)
    {
      DBTransaction.rollback();
      Logger.error("Speichern fehlgeschlagen", e);
      GUI.getStatusBar().setErrorText(e.getMessage());
    }
  }

  public void handleStoreMail()
  {
    try
    {
      DBTransaction.starten();

      Einstellungen.setEinstellung(Property.SMTPSERVER,
          (String) smtp_server.getValue());
      Integer port = (Integer) smtp_port.getValue();
      if (port != null)
      {
        Einstellungen.setEinstellung(Property.SMTPPORT, port.toString());
      }
      else
      {
        Einstellungen.setEinstellung(Property.SMTPPORT, null);
      }
      Einstellungen.setEinstellung(Property.SMTPAUTHUSER,
          (String) smtp_auth_user.getValue());
      Einstellungen.setSmtpAuthPwd((String) smtp_auth_pwd.getValue());
      Einstellungen.setEinstellung(Property.SMTPFROMADDRESS,
          (String) smtp_from_address.getValue());
      Einstellungen.setEinstellung(Property.SMTPFROMANZEIGENAME,
          (String) smtp_from_anzeigename.getValue());
      Einstellungen.setEinstellung(Property.SMTPSSL,
          (Boolean) smtp_ssl.getValue());
      Einstellungen.setEinstellung(Property.SMTPSTARTTLS,
          (Boolean) smtp_starttls.getValue());
      Einstellungen.setEinstellung(Property.MAILVERZOEGERUNG,
          (Integer) mailverzoegerung.getValue());
      Einstellungen.setEinstellung(Property.MAILALWAYSCC,
          (String) alwaysCcTo.getValue());
      Einstellungen.setEinstellung(Property.MAILALWAYSBCC,
          (String) alwaysBccTo.getValue());

      Einstellungen.setEinstellung(Property.COPYTOIMAPFOLDER,
          (Boolean) copyToImapFolder.getValue());
      Einstellungen.setEinstellung(Property.IMAPHOST,
          (String) imapHost.getValue());
      port = (Integer) imapPort.getValue();
      if (port != null)
      {
        Einstellungen.setEinstellung(Property.IMAPPORT, port.toString());
      }
      else
      {
        Einstellungen.setEinstellung(Property.IMAPPORT, null);
      }
      Einstellungen.setEinstellung(Property.IMAPAUTHUSER,
          (String) imapAuthUser.getValue());
      Einstellungen.setImapAuthPwd(((String) imapAuthPwd.getValue()));
      Einstellungen.setEinstellung(Property.IMAPSSL,
          (Boolean) imap_ssl.getValue());
      Einstellungen.setEinstellung(Property.IMAPSTARTTLS,
          (Boolean) imap_starttls.getValue());
      Einstellungen.setEinstellung(Property.IMAPSENTFOLDER,
          (String) imapSentFolder.getValue());
      Einstellungen.setEinstellung(Property.MAILSIGNATUR,
          (String) mailsignatur.getValue());

      Einstellungen.setEinstellung(Property.ANHANGSPEICHERN,
          (Boolean) anhangspeichern.getValue());

      DBTransaction.commit();

      GUI.getStatusBar().setSuccessText("Einstellungen gespeichert");
    }
    catch (RemoteException | ApplicationException e)
    {
      DBTransaction.rollback();
      Logger.error("Speichern fehlgeschlagen", e);
      GUI.getStatusBar().setErrorText(e.getMessage());
    }
  }

  public void handleStoreStatistik()
  {
    try
    {
      DBTransaction.starten();

      Einstellungen.setEinstellung(Property.ALTERSGRUPPEN,
          (String) getAltersgruppen().getValue());
      Einstellungen.setEinstellung(Property.JUBILAEEN,
          (String) getJubilaeen().getValue());
      Einstellungen.setEinstellung(Property.ALTERSJUBILAEEN,
          (String) getAltersjubilaeen().getValue());
      Integer jubilaeumStartAlter = (Integer) jubilarStartAlter.getValue();
      Einstellungen.setEinstellung(Property.JUBILARSTARTALTER,
          jubilaeumStartAlter);
      DBTransaction.commit();

      GUI.getStatusBar().setSuccessText("Einstellungen gespeichert");
    }
    catch (RemoteException | ApplicationException e)
    {
      DBTransaction.rollback();
      Logger.error("Speichern fehlgeschlagen", e);
      GUI.getStatusBar().setErrorText(e.getMessage());
    }
  }

  public void handleStoreMitgliedAnsicht()
  {
    try
    {
      Einstellungen.setSettingInt("AnzahlSpaltenStammdaten",
          (Integer) getAnzahlSpaltenStammdatenInput().getValue());
      Einstellungen.setSettingInt("AnzahlSpaltenZusatzfelder",
          (Integer) getAnzahlSpaltenZusatzfelderInput().getValue());
      Einstellungen.setSettingInt("AnzahlSpaltenMitgliedschaft",
          (Integer) getAnzahlSpaltenMitgliedschaftInput().getValue());
      Einstellungen.setSettingInt("AnzahlSpaltenZahlung",
          (Integer) getAnzahlSpaltenZahlungInput().getValue());
      Einstellungen.setSettingBoolean("ZeigeStammdatenInTab",
          (Boolean) getZeigeStammdatenInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeMitgliedschaftInTab",
          (Boolean) getZeigeMitgliedschaftInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeZahlungInTab",
          (Boolean) getZeigeZahlungInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeZusatzbetraegeInTab",
          (Boolean) getZeigeZusatzbetrageInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeMitgliedskontoInTab",
          (Boolean) getZeigeMitgliedskontoInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeVermerkeInTab",
          (Boolean) getZeigeVermerkeInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeWiedervorlageInTab",
          (Boolean) getZeigeWiedervorlageInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeMailsInTab",
          (Boolean) getZeigeMailsInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeEigenschaftenInTab",
          (Boolean) getZeigeEigenschaftenInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeZusatzfelderInTab",
          (Boolean) getZeigeZusatzfelderInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeLehrgaengeInTab",
          (Boolean) getZeigeLehrgaengeInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeFotoInTab",
          (Boolean) getZeigeFotoInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeLesefelderInTab",
          (Boolean) getZeigeLesefelderInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeArbeitseinsatzInTab",
          (Boolean) getZeigeArbeitseinsatzInTabCheckbox().getValue());
      Einstellungen.setSettingBoolean("ZeigeDokumenteInTab",
          (Boolean) getZeigeDokumenteInTabCheckbox().getValue());

      GUI.getStatusBar().setSuccessText("Einstellungen gespeichert");
    }
    catch (RemoteException e)
    {
      GUI.getStatusBar().setErrorText(e.getMessage());
    }
  }

  public void handleStoreReports()
  {
    try
    {
      DBTransaction.starten();

      Einstellungen.setEinstellung(Property.KONTONUMMERINBUCHUNGSLISTE,
          (Boolean) kontonummer_in_buchungsliste.getValue());
      Einstellungen.setEinstellung(
          Property.WIRTSCHFTSPLAN_IST_NICHT_ABGESCHLOSSEN,
          (Boolean) getWirtschaftsplanIstAbgeschlossen().getValue());
      Formular formular = (Formular) formularHintergrund.getValue();
      if (formular != null)
      {
        Einstellungen.setEinstellung(Property.FORMULAR_HINTERGRUND,
            formular.getID());
      }
      else
      {
        Einstellungen.setEinstellung(Property.FORMULAR_HINTERGRUND, "");
      }
      formular = (Formular) formularVordergrund.getValue();
      if (formular != null)
      {
        Einstellungen.setEinstellung(Property.FORMULAR_VORDERGRUND,
            formular.getID());
      }
      else
      {
        Einstellungen.setEinstellung(Property.FORMULAR_VORDERGRUND, "");
      }
      Einstellungen.setEinstellung(Property.TABELLEN_HEADER_TRANSPARENT,
          (Boolean) headerTransparent.getValue());
      Einstellungen.setEinstellung(Property.TABELLEN_ZELLEN_TRANSPARENT,
          (Boolean) zellenTransparent.getValue());
      DBTransaction.commit();

      GUI.getStatusBar().setSuccessText("Einstellungen gespeichert");
    }
    catch (IOException | ApplicationException e)
    {
      DBTransaction.rollback();
      Logger.error("Speichern fehlgeschlagen", e);
      GUI.getStatusBar().setErrorText(e.getMessage());
    }
  }

  /**
   * Hilfsklasse zum Aktualisieren des Kommentars hinter SEPADatumOffset
   */
  private class SEPADatumOffsetListener implements Listener
  {
    @Override
    public void handleEvent(Event event)
    {
      try
      {
        int start = ((Integer) getSEPADatumOffset().getValue()).intValue();
        if (start == 1)
        {
          getSEPADatumOffset().setComment("1 Tage");
        }
        else
        {
          getSEPADatumOffset().setComment(start + " Tage");
        }
      }
      catch (Exception e)
      {
        Logger.error("unable to update comment", e);
      }
    }
  }

  /**
   * Hilfsklasse zum Aktualisieren des Kommentars von MailVerzoegerung.
   */
  private class MailVerzoegerungListener implements Listener
  {
    @Override
    public void handleEvent(Event event)
    {
      try
      {
        int pause = ((Integer) getMailVerzoegerung().getValue()).intValue();
        if (pause == 0)
        {
          getMailVerzoegerung().setComment("keine Pause");
        }
        else
        {
          getMailVerzoegerung().setComment(pause + " Millisekunden");
        }
      }
      catch (Exception e)
      {
        Logger.error("unable to update comment", e);
      }
    }
  }

}
