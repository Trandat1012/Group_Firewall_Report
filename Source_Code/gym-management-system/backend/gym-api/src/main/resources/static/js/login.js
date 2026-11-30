const toggle = document.querySelector('.password-toggle');
const password = document.querySelector('#password');
const loginForm = document.querySelector('.login-form');
const phone = document.querySelector('#phone');
const temporaryAlert = document.querySelector('.alert--temporary');

if (toggle && password) {
  toggle.addEventListener('click', () => {
    const isVisible = password.type === 'text';
    password.type = isVisible ? 'password' : 'text';
    toggle.setAttribute('aria-pressed', String(!isVisible));
    toggle.setAttribute('aria-label', isVisible ? 'Hiện mật khẩu' : 'Ẩn mật khẩu');
  });
}

if (temporaryAlert) {
  window.setTimeout(() => temporaryAlert.remove(), 3000);
}

if (loginForm && phone && password) {
  const fields = [
    {
      input: phone,
      emptyMessage: 'Vui lòng nhập số điện thoại.',
      invalidMessage: 'Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0.',
      isValid: (value) => /^0\d{9}$/.test(value)
    },
    {
      input: password,
      emptyMessage: 'Vui lòng nhập mật khẩu.',
      invalidMessage: 'Mật khẩu phải có ít nhất 8 ký tự, gồm cả chữ và số.',
      isValid: (value) => /[A-Za-z]/.test(value) && /\d/.test(value) && value.length >= 8
    }
  ];

  const validateField = ({ input, emptyMessage, invalidMessage, isValid }) => {
    const error = document.querySelector(`#${input.id}-error`);
    const value = input.value.trim();
    const isEmpty = value === '';
    const invalid = !isEmpty && !isValid(value);

    input.classList.toggle('field__input--invalid', isEmpty || invalid);
    input.setAttribute('aria-invalid', String(isEmpty || invalid));
    if (error) error.textContent = isEmpty ? emptyMessage : (invalid ? invalidMessage : '');
    return !isEmpty && !invalid;
  };

  fields.forEach((field) => {
    field.input.addEventListener('input', () => validateField(field));
  });

  loginForm.addEventListener('submit', (event) => {
    const validationResults = fields.map((field) => ({ field, valid: validateField(field) }));
    const firstInvalid = validationResults.find((result) => !result.valid);
    if (firstInvalid) {
      event.preventDefault();
      firstInvalid.field.input.focus();
    }
  });
}
