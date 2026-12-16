package powergrid.gui;

// Слушатель события «очередное значение данных» для периодической передачи данных элементу GUI
public interface NextValueListener {

    double nextValue();
}
