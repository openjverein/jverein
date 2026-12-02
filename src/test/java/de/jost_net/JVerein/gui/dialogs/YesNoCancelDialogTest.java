package de.jost_net.JVerein.gui.dialogs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.gui.action.DeleteAction;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.dialogs.AbstractDialog;
import de.willuhn.jameica.gui.parts.ButtonArea;
import de.willuhn.jameica.gui.util.SimpleContainer;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.OperationCanceledException;

class YesNoCancelDialogTest
{
  @Test
  void deletionDialogDefaultsAndFocusesCancel() throws Exception
  {
    checkDefault(true, false);
    checkDefault(true, true);
  }

  @Test
  void otherDialogsKeepYesAsDefault() throws Exception
  {
    checkDefault(false, true);
  }

  @Test
  void deleteActionConfiguresCancelAsDefault() throws Exception
  {
    JVereinDBObject object = mock(JVereinDBObject.class);
    try (MockedConstruction<YesNoCancelDialog> dialogs = Mockito
        .mockConstruction(YesNoCancelDialog.class, (dialog, context) ->
            when(dialog.open()).thenReturn(YesNoCancelDialog.CANCEL)))
    {
      assertThrows(OperationCanceledException.class,
          () -> new DeleteAction().handleAction(object));
      verify(dialogs.constructed().get(0)).setCancelDefault(true);
      verify(object, Mockito.never()).delete();
    }
  }

  private void checkDefault(boolean cancelDefault, boolean withNo)
      throws Exception
  {
    try (MockedStatic<Application> application = Mockito
        .mockStatic(Application.class);
        MockedConstruction<SimpleContainer> containers = Mockito
            .mockConstruction(SimpleContainer.class);
        MockedConstruction<ButtonArea> areas = Mockito
            .mockConstruction(ButtonArea.class))
    {
      YesNoCancelDialog dialog = new YesNoCancelDialog(
          AbstractDialog.POSITION_CENTER, withNo);
      dialog.setCancelDefault(cancelDefault);
      Shell shell = mock(Shell.class);
      Button cancel = mock(Button.class);
      when(shell.getDefaultButton()).thenReturn(cancel);
      when(shell.computeSize(400, SWT.DEFAULT)).thenReturn(new Point(400, 200));
      Field shellField = AbstractDialog.class.getDeclaredField("shell");
      shellField.setAccessible(true);
      shellField.set(dialog, shell);

      dialog.paint(mock(Composite.class));
      ButtonArea area = areas.constructed().get(0);
      verify(area).addButton(eq("Ja"), any(Action.class), eq(null),
          eq(!cancelDefault), eq("ok.png"));
      verify(area).addButton(eq("Abbrechen"), any(Action.class), eq(null),
          eq(cancelDefault), eq("process-stop.png"));
      if (withNo)
      {
        verify(area).addButton(eq("Nein"), any(Action.class), eq(null),
            eq(false), eq("nok.png"));
      }
      else
      {
        verify(area, never()).addButton(eq("Nein"), any(Action.class),
            eq(null), eq(false), eq("nok.png"));
      }
      assertEquals(YesNoCancelDialog.CANCEL, dialog.getData());
      if (cancelDefault)
      {
        ArgumentCaptor<Listener> listener = ArgumentCaptor.forClass(Listener.class);
        verify(shell).addListener(eq(SWT.Activate), listener.capture());
        listener.getValue().handleEvent(new Event());
        verify(cancel).setFocus();
        verify(shell).removeListener(SWT.Activate, listener.getValue());
      }
      else
      {
        verify(shell, never()).addListener(eq(SWT.Activate), any(Listener.class));
      }
    }
  }
}
