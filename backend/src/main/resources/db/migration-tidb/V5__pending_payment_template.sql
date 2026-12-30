-- Message used by the WhatsApp button on a pending payment: names the BC and the month that is still unpaid.
INSERT INTO message_templates (code, language, subject, body, created_at, updated_at) VALUES
('PENDING_PAYMENT', 'EN', 'Please pay your pending BC amount - {BCName}',
 'Hello {MemberName},\n\nPlease pay your pending amount for the BC.\n\nBC Name:\n{BCName}\n\nPending Month:\n{Month}\n\nDue Date:\n{DueDate}\n\nAmount:\n₹{Amount}\n\nFine:\n₹{FineAmount}\n\nTotal to pay:\n₹{TotalDue}\n\nPlease pay as soon as possible.\n\n{Organization}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('PENDING_PAYMENT', 'KN', 'ನಿಮ್ಮ ಬಾಕಿ ಬಿಸಿ ಮೊತ್ತವನ್ನು ಪಾವತಿಸಿ - {BCName}',
 'ನಮಸ್ಕಾರ {MemberName},\n\nದಯವಿಟ್ಟು ನಿಮ್ಮ ಬಾಕಿ ಬಿಸಿ ಮೊತ್ತವನ್ನು ಪಾವತಿಸಿ.\n\nಬಿಸಿ ಹೆಸರು:\n{BCName}\n\nಬಾಕಿ ತಿಂಗಳು:\n{Month}\n\nಕೊನೆಯ ದಿನಾಂಕ:\n{DueDate}\n\nಮೊತ್ತ:\n₹{Amount}\n\nದಂಡ:\n₹{FineAmount}\n\nಒಟ್ಟು ಪಾವತಿಸಬೇಕಾದ ಮೊತ್ತ:\n₹{TotalDue}\n\nದಯವಿಟ್ಟು ಆದಷ್ಟು ಬೇಗ ಪಾವತಿಸಿ.\n\n{Organization}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('PENDING_PAYMENT', 'MR', 'कृपया तुमची बाकी बीसी रक्कम भरा - {BCName}',
 'नमस्कार {MemberName},\n\nकृपया तुमची बाकी बीसी रक्कम भरा.\n\nबीसी नाव:\n{BCName}\n\nबाकी महिना:\n{Month}\n\nशेवटची तारीख:\n{DueDate}\n\nरक्कम:\n₹{Amount}\n\nदंड:\n₹{FineAmount}\n\nएकूण भरायची रक्कम:\n₹{TotalDue}\n\nकृपया लवकरात लवकर भरा.\n\n{Organization}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));
