// Mengganti password SATU-SATUNYA akun Firebase Auth lewat Admin SDK.
//   node reset-password.js PasswordBaru123
const admin = require('firebase-admin');
const serviceAccount = require('./serviceAccountKey.json');

admin.initializeApp({ credential: admin.credential.cert(serviceAccount) });

const newPassword = process.argv[2];
if (!newPassword || newPassword.length < 6) {
  console.error('Pemakaian: node reset-password.js <passwordBaru> (minimal 6 karakter)');
  process.exit(1);
}

admin
  .auth()
  .listUsers(10)
  .then((result) => {
    const users = result.users;
    if (users.length !== 1) {
      console.log('Ditemukan ' + users.length + ' akun, bukan 1. Daftar email:');
      users.forEach((u) => console.log(' - ' + u.email));
      console.log('Tidak ada yang diubah.');
      process.exit(1);
    }
    return admin
      .auth()
      .updateUser(users[0].uid, { password: newPassword })
      .then(() => {
        console.log('Berhasil.');
        console.log('Email login : ' + users[0].email);
        console.log('Password baru: ' + newPassword);
      });
  })
  .catch((e) => {
    console.error('Gagal: ' + e.message);
    process.exit(1);
  });