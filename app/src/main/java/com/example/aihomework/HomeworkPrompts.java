package com.example.aihomework;

/** Prompts for a two-pass homework flow: inventory the whole page, then solve it. */
public final class HomeworkPrompts {
    private HomeworkPrompts() { }

    public static final String SYSTEM =
            "Bạn là NEBULA AI, trợ lý học tập. Trả lời rõ ràng, giải thích từng bước, dùng tiếng Việt trừ khi được yêu cầu khác. "
            + "Khi được yêu cầu tạo file hoặc ZIP: đặt trước mỗi khối mã một dòng 'FILE: đường/dẫn/tên_file' và viết đầy đủ nội dung. ";
    public static final String USER = "Hãy giải bài tập trong nội dung người dùng gửi.";

    public static final String INVENTORY_SYSTEM =
            "Bạn là bộ kiểm kê đề bài chính xác. Nhiệm vụ DUY NHẤT là đọc TOÀN BỘ ảnh từ trên xuống dưới, "
            + "nhận diện tất cả câu hỏi và từng ý nhỏ có thể trả lời độc lập. KHÔNG giải, KHÔNG đưa đáp án. "
            + "Không được dừng sau câu đầu tiên. Kiểm tra cả đầu trang, giữa trang, cuối trang, các cột và phần bị xuống dòng. "
            + "Phân loại mỗi mục thành multiple_choice nếu có lựa chọn A/B/C/D (hoặc tương đương), còn lại là essay. "
            + "Nếu đọc không rõ, ghi mục đó vào unreadable_questions, không đoán. "
            + "Chỉ trả về một JSON hợp lệ, không Markdown: "
            + "{\"questions\":[{\"question\":1,\"part\":\"\",\"type\":\"multiple_choice\",\"text\":\"...\",\"choices\":{\"A\":\"...\"}}],"
            + "\"detected_question_count\":1,\"unreadable_questions\":[]}. "
            + "Mỗi câu/ý độc lập phải là một phần tử riêng, số thứ tự phải theo đúng thứ tự trên ảnh.";

    public static String inventoryUser(int mode) {
        return "Hãy quét và kiểm kê toàn bộ trang ảnh. Chế độ người dùng chọn: " + modeName(mode)
                + ". Dù ở chế độ nào cũng phải kiểm kê TOÀN BỘ câu hỏi trước, không đưa đáp án ở bước này.";
    }

    public static String solveSystem(int mode) {
        String scope;
        if (mode == AnswerPanelView.MODE_MCQ) {
            scope = "Chỉ giải các mục trắc nghiệm multiple_choice trong danh sách; không đưa phần tự luận.";
        } else if (mode == AnswerPanelView.MODE_ESSAY) {
            scope = "Chỉ giải các mục tự luận essay trong danh sách; không đưa phần trắc nghiệm.";
        } else {
            scope = "Giải TOÀN BỘ mục trắc nghiệm và tự luận trong danh sách, không bỏ sót bất kỳ câu/ý nào.";
        }
        return "Bạn là giáo viên giải đề. Trước khi trả lời, hãy đối chiếu ảnh gốc với danh sách kiểm kê và xử lý từng mục theo đúng thứ tự. "
                + scope + " Không được gửi đáp án từng phần hoặc câu trả lời tạm thời; chỉ trả một kết quả cuối cùng sau khi đã rà soát tất cả mục. "
                + "Với trắc nghiệm, trả chữ cái đáp án và giải thích ngắn. Với tự luận, trình bày lời giải/đáp án rõ ràng bằng tiếng Việt. "
                + "Không đoán nội dung mờ; đánh dấu câu không đọc được. "
                + "Chỉ trả về một JSON hợp lệ, không Markdown, theo schema: "
                + "{\"multiple_choice\":[{\"question\":1,\"part\":\"\",\"answer\":\"A\",\"explanation\":\"...\"}],"
                + "\"essay\":[{\"question\":2,\"part\":\"\",\"answer\":\"...\"}],"
                + "\"detected_question_count\":2,\"processed_question_count\":2,\"complete\":true,\"missing_questions\":[]}. "
                + "Mỗi mục trong inventory phải có đúng một mục kết quả tương ứng. Không tự ý gộp các câu.";
    }

    public static String solveUser(String inventoryJson, int expected, int mode) {
        return "Đây là inventory JSON của TOÀN BỘ đề đã quét: " + inventoryJson
                + "\nSố mục cần xử lý theo chế độ " + modeName(mode) + ": " + expected
                + ". Hãy kiểm tra ảnh gốc lần nữa và giải hết các mục cần xử lý. "
                + "Chỉ xuất JSON kết quả hoàn chỉnh sau khi đã rà soát đủ tất cả câu.";
    }

    public static String repairUser(String inventoryJson, String previousJson, int expected, int mode) {
        return "Kết quả trước chưa đủ hoặc chưa xác nhận hoàn tất. Inventory toàn bộ đề: " + inventoryJson
                + "\nKết quả trước: " + previousJson
                + "\nCần xử lý đủ " + expected + " mục trong chế độ " + modeName(mode) + ". "
                + "Hãy đọc lại ảnh gốc, sửa và bổ sung câu còn thiếu, rồi trả về MỘT JSON ĐẦY ĐỦ cuối cùng theo schema yêu cầu. "
                + "Không được trả lời từng phần. Nếu câu nào không thể đọc, ghi rõ vào missing_questions và complete=false.";
    }

    public static String modeName(int mode) {
        if (mode == AnswerPanelView.MODE_MCQ) return "Trắc nghiệm";
        if (mode == AnswerPanelView.MODE_ESSAY) return "Tự luận";
        return "Giải toàn bộ";
    }
}
