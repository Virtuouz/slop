/** Run alongside Edit.java with assertions enabled. */
class EditTest {
    public static void main(String[] args) {
        int red = 0xff0000;
        int blue = 0x0000ff;
        int black = 0xff000000;
        assert Edit.compose(red, blue, 0, 0, 0, 0) == red;
        assert Edit.compose(red, blue, 500, 0, 0, 0) == 0x800080;
        assert Edit.compose(red, blue, 1000, 0, 0, 0) == blue;
        assert Edit.compose(red, blue, 250, black, 0, 0) == 0;
        assert Edit.compose(red, blue, 250, black, 0x8000ffff, 0) == 0x008080;
        assert Edit.compose(red, blue, 250, black, 0x8000ffff, 0xffffffff) == 0xffffff;
    }
}
