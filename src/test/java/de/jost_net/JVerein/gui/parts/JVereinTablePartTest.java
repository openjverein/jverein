package de.jost_net.JVerein.gui.parts;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Path;

import org.eclipse.swt.widgets.Control;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.Config;

class JVereinTablePartTest
{
  @Test
  void focusesOnlyAnAvailableControl(@TempDir Path tempDir) throws Exception
  {
    Config config = mock(Config.class);
    when(config.getConfigDir()).thenReturn(tempDir.toString());
    JVereinTablePart part;
    try (MockedStatic<Application> application = Mockito
        .mockStatic(Application.class))
    {
      application.when(Application::getConfig).thenReturn(config);
      part = Mockito.mock(JVereinTablePart.class, Mockito.CALLS_REAL_METHODS);
    }
    Control control = mock(Control.class);
    when(control.setFocus()).thenReturn(true);
    assertFalse(part.focus());

    Field field = JVereinTablePart.class.getDeclaredField("tableControl");
    field.setAccessible(true);
    field.set(part, control);
    assertTrue(part.focus());
    verify(control).setFocus();

    when(control.isDisposed()).thenReturn(true);
    assertFalse(part.focus());
    verify(control, Mockito.times(1)).setFocus();
  }
}
